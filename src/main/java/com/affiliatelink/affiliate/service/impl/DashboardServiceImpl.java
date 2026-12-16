package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.dto.CampaignPerformance;
import com.affiliatelink.affiliate.dto.ClickStats;
import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.dto.Earnings;
import com.affiliatelink.affiliate.dto.ParticipationPerformance;
import com.affiliatelink.affiliate.entity.CampaignBudget;
import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.entity.enums.CommissionStatus;
import com.affiliatelink.affiliate.mapper.CommissionMapper;
import com.affiliatelink.affiliate.repository.AffiliateClickRepository;
import com.affiliatelink.affiliate.repository.CampaignBudgetRepository;
import com.affiliatelink.affiliate.repository.CommissionRepository;
import com.affiliatelink.affiliate.repository.ConversionRepository;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.repository.projection.ClickCount;
import com.affiliatelink.affiliate.repository.projection.CommissionTotal;
import com.affiliatelink.affiliate.repository.projection.ConversionCount;
import com.affiliatelink.affiliate.service.DashboardService;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tableaux de bord (US6).
 *
 * <p>Pour une page de N lignes : 1 requête pour la page, puis 1 requête d'agrégation par
 * indicateur (clics, conversions, commissions) pour TOUTES les lignes de la page à la fois
 * ({@code ... in :ids group by ...}). Jamais une requête par ligne pour les compteurs, et
 * jamais les clics chargés en mémoire pour les compter en Java.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardServiceImpl.class);

    private final ParticipationRepository participationRepository;
    private final AffiliateClickRepository clickRepository;
    private final ConversionRepository conversionRepository;
    private final CommissionRepository commissionRepository;
    private final CampaignBudgetRepository budgetRepository;
    private final CommissionMapper commissionMapper;
    private final OfferApi offerApi;

    // ---------------- Publisher ----------------

    @Override
    public Page<ParticipationPerformance> publisherParticipations(Long publisherId, Pageable pageable) {
        // Filtre de propriété dans la requête : la page ne contient que SES participations.
        Page<Participation> page = participationRepository.findByPublisherId(publisherId, pageable);
        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Long> participationIds = page.map(Participation::getId).toList();
        List<Long> campaignIds = page.map(Participation::getCampaignId).toList();

        Map<Long, ClickCount> clicks = byId(clickRepository.countByParticipation(participationIds), ClickCount::groupId);
        Map<Long, ConversionCount> conversions =
                byId(conversionRepository.countByParticipation(participationIds), ConversionCount::groupId);
        Map<Long, Earnings> earnings = earningsByCampaign(commissionRepository.sumForPublisher(publisherId, campaignIds));

        return page.map(p -> new ParticipationPerformance(
                p.getId(),
                p.getCampaignId(),
                offerApi.getCampaign(p.getCampaignId()).name(),
                p.getAffiliateCode(),
                p.getStatusParticipation(),
                clickStats(clicks.get(p.getId())),
                conversionTotal(conversions.get(p.getId())),
                earnings.getOrDefault(p.getCampaignId(), zeroEarnings())));
    }

    @Override
    public Page<CommissionResponse> publisherCommissions(Long publisherId, CommissionStatus status, Pageable pageable) {
        return (status == null
                ? commissionRepository.findByPublisherId(publisherId, pageable)
                : commissionRepository.findByPublisherIdAndStatus(publisherId, status, pageable))
                .map(commissionMapper::toResponse);
    }

    // ---------------- Advertiser ----------------

    @Override
    public Page<CampaignPerformance> advertiserCampaigns(Long advertiserId, Pageable pageable) {
        // La liste de SES campagnes vient du module offre (filtre de propriété dans la requête).
        Page<CampaignInfo> page = offerApi.getAdvertiserCampaigns(advertiserId, pageable);
        if (page.isEmpty()) {
            return Page.empty(pageable);
        }
        return toPerformances(page.getContent(), page);
    }

    @Override
    public CampaignPerformance advertiserCampaign(Long advertiserId, Long campaignId) {
        CampaignInfo campaign = offerApi.getCampaign(campaignId);   // 404 si inconnue
        if (!advertiserId.equals(campaign.advertiserId())) {
            log.warn("Ownership check failed campaignId={} callerId={}", campaignId, advertiserId);
            throw new AccessDeniedException("Not the owner of this campaign");
        }
        return toPerformances(List.of(campaign), null).getContent().get(0);
    }

    @Override
    public Page<CommissionResponse> advertiserCommissions(Long advertiserId, CommissionStatus status, Pageable pageable) {
        return (status == null
                ? commissionRepository.findByAdvertiserId(advertiserId, pageable)
                : commissionRepository.findByAdvertiserIdAndStatus(advertiserId, status, pageable))
                .map(commissionMapper::toResponse);
    }

    // ---------------- Agrégation ----------------

    private Page<CampaignPerformance> toPerformances(List<CampaignInfo> campaigns, Page<CampaignInfo> page) {
        List<Long> ids = campaigns.stream().map(CampaignInfo::id).toList();

        Map<Long, ClickCount> clicks = byId(clickRepository.countByCampaign(ids), ClickCount::groupId);
        Map<Long, ConversionCount> conversions = byId(conversionRepository.countByCampaign(ids), ConversionCount::groupId);
        Map<Long, Earnings> commissions = earningsByCampaign(commissionRepository.sumByCampaign(ids));
        Map<Long, CampaignBudget> budgets = byId(budgetRepository.findAllById(ids), CampaignBudget::getCampaignId);

        Function<CampaignInfo, CampaignPerformance> toPerformance = c -> {
            // Pas encore de ligne de budget : aucune commission n'a été créée, rien n'est engagé.
            CampaignBudget budget = budgets.get(c.id());
            BigDecimal consumed = budget == null ? BigDecimal.ZERO : budget.getConsumedAmount();
            BigDecimal total = budget == null ? c.budget() : budget.getTotalAmount();
            return new CampaignPerformance(
                    c.id(), c.name(), c.status(), c.payoutModel(),
                    clickStats(clicks.get(c.id())),
                    conversionTotal(conversions.get(c.id())),
                    commissions.getOrDefault(c.id(), zeroEarnings()),
                    total, consumed, total.subtract(consumed));
        };

        return page == null
                ? new PageImpl<>(campaigns.stream().map(toPerformance).toList())
                : page.map(toPerformance);
    }

    private static Map<Long, Earnings> earningsByCampaign(List<CommissionTotal> totals) {
        Map<Long, Map<CommissionStatus, BigDecimal>> grouped = new HashMap<>();
        for (CommissionTotal t : totals) {
            grouped.computeIfAbsent(t.campaignId(), id -> new EnumMap<>(CommissionStatus.class))
                    .put(t.status(), t.amount());
        }
        Map<Long, Earnings> result = new HashMap<>();
        grouped.forEach((campaignId, byStatus) -> result.put(campaignId, new Earnings(
                byStatus.getOrDefault(CommissionStatus.PENDING, BigDecimal.ZERO),
                byStatus.getOrDefault(CommissionStatus.VALIDATED, BigDecimal.ZERO),
                byStatus.getOrDefault(CommissionStatus.REJECTED, BigDecimal.ZERO))));
        return result;
    }

    private static <T> Map<Long, T> byId(Collection<T> rows, Function<T, Long> id) {
        return rows.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static ClickStats clickStats(ClickCount count) {
        return count == null ? ClickStats.of(0, 0) : ClickStats.of(count.total(), count.billable());
    }

    private static long conversionTotal(ConversionCount count) {
        return count == null ? 0 : count.total();
    }

    private static Earnings zeroEarnings() {
        return new Earnings(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
