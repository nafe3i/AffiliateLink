package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.entity.AffiliateClick;
import com.affiliatelink.affiliate.entity.CampaignBudget;
import com.affiliatelink.affiliate.entity.Commission;
import com.affiliatelink.affiliate.entity.Conversion;
import com.affiliatelink.affiliate.mapper.CommissionMapper;
import com.affiliatelink.affiliate.observability.AffiliateMetrics;
import com.affiliatelink.affiliate.observability.DecisionCommission;
import com.affiliatelink.affiliate.observability.ModeleCommission;
import com.affiliatelink.affiliate.repository.CampaignBudgetRepository;
import com.affiliatelink.affiliate.repository.CommissionRepository;
import com.affiliatelink.affiliate.service.CommissionService;
import com.affiliatelink.common.events.BudgetExhausted;
import com.affiliatelink.common.exception.affiliate.BudgetExhaustedException;
import com.affiliatelink.common.exception.affiliate.CommissionNotFoundException;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class CommissionServiceImpl implements CommissionService {

    private static final Logger log = LoggerFactory.getLogger(CommissionServiceImpl.class);

    private static final String CPA_PERCENT = "CPA_PERCENT";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    // Plus petite commission possible au pourcentage : 1 centime.
    private static final BigDecimal ONE_CENT = new BigDecimal("0.01");

    private final CampaignBudgetRepository budgetRepository;
    private final CommissionRepository commissionRepository;
    private final CommissionMapper commissionMapper;
    private final OfferApi offerApi;
    private final ApplicationEventPublisher eventPublisher;
    private final AffiliateMetrics metrics;
    private final Clock clock;

    @Autowired
    public CommissionServiceImpl(CampaignBudgetRepository budgetRepository,
                                 CommissionRepository commissionRepository,
                                 CommissionMapper commissionMapper,
                                 OfferApi offerApi,
                                 ApplicationEventPublisher eventPublisher,
                                 AffiliateMetrics metrics) {
        this(budgetRepository, commissionRepository, commissionMapper, offerApi, eventPublisher, metrics,
                Clock.systemUTC());
    }

    // Horloge injectable, pour les tests (même schéma que ClickServiceImpl).
    CommissionServiceImpl(CampaignBudgetRepository budgetRepository,
                          CommissionRepository commissionRepository,
                          CommissionMapper commissionMapper,
                          OfferApi offerApi,
                          ApplicationEventPublisher eventPublisher,
                          AffiliateMetrics metrics,
                          Clock clock) {
        this.budgetRepository = budgetRepository;
        this.commissionRepository = commissionRepository;
        this.commissionMapper = commissionMapper;
        this.offerApi = offerApi;
        this.eventPublisher = eventPublisher;
        this.metrics = metrics;
        this.clock = clock;
    }

    // MANDATORY : refuse d'être appelé hors transaction. La commission doit être validée
    // ou annulée AVEC le clic ou la conversion qui l'a créée.
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Commission> createForClick(AffiliateClick click, Long publisherId, CampaignInfo campaign) {
        BigDecimal amount = campaign.payoutValue();
        Instant now = Instant.now(clock);

        if (!reserve(campaign, amount, now)) {
            log.debug("Billable click without commission, budget exhausted campaignId={}", campaign.id());
            return Optional.empty();
        }

        Commission saved = commissionRepository.save(
                Commission.forClick(click, publisherId, campaign.advertiserId(), amount, now));
        log.debug("Commission created commissionId={} campaignId={} amount={}",
                saved.getId(), saved.getCampaignId(), saved.getAmount());
        metrics.commissionCreee(ModeleCommission.CPC);   // compté au commit seulement
        return Optional.of(saved);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Commission> createForConversion(Conversion conversion, Long publisherId, CampaignInfo campaign) {
        BigDecimal amount = commissionAmount(campaign, conversion.getSaleAmount());
        if (amount.signum() <= 0) {
            // INFO (brief 3) : une vente acceptée SANS commission surprend la marque et le publisher,
            // le support doit pouvoir l'expliquer.
            log.info("Commission rounded to zero, none created conversionId={}", conversion.getId());
            return Optional.empty();
        }

        Instant now = Instant.now(clock);
        if (!reserve(campaign, amount, now)) {
            // L'exception annule toute la transaction : la conversion n'est pas enregistrée non plus.
            throw new BudgetExhaustedException("Le budget de la campagne est épuisé");
        }

        Commission saved = commissionRepository.save(
                Commission.forConversion(conversion, publisherId, amount, now));
        // INFO (brief 3) : de l'argent est réservé pour un publisher, événement métier à garder en prod.
        // (createForClick reste en DEBUG : en CPC il y a une commission par clic, le volume serait énorme ;
        // leur nombre sera suivi par la métrique affiliate.commissions, US5.)
        log.info("Commission created commissionId={} conversionId={} campaignId={} amount={}",
                saved.getId(), conversion.getId(), saved.getCampaignId(), saved.getAmount());
        metrics.commissionCreee(ModeleCommission.fromPayoutModel(campaign.payoutModel()));
        return Optional.of(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Commission> findForConversion(Long conversionId) {
        return commissionRepository.findByConversionId(conversionId);
    }

    // ---------------- US5 : validation et refus ----------------

    @Override
    @Transactional
    public CommissionResponse validate(Long advertiserId, Long commissionId) {
        Commission commission = lockOwnedCommission(advertiserId, commissionId);

        commission.validate(Instant.now(clock));   // 409 si déjà décidée

        // INFO (brief 3) : décision de la marque qui rend la commission payable.
        log.info("Commission validated commissionId={} campaignId={} advertiserId={}",
                commissionId, commission.getCampaignId(), advertiserId);
        metrics.commissionDecidee(DecisionCommission.VALIDEE);
        return commissionMapper.toResponse(commission);
    }

    @Override
    @Transactional
    public CommissionResponse reject(Long advertiserId, Long commissionId, String reason) {
        Commission commission = lockOwnedCommission(advertiserId, commissionId);

        commission.reject(reason, Instant.now(clock));   // 409 si déjà décidée

        // Le montant revient au budget, sous le verrou du budget : un prélèvement simultané
        // (nouvelle vente, nouveau clic) passe avant ou après, jamais en même temps.
        CampaignInfo campaign = offerApi.getCampaign(commission.getCampaignId());
        CampaignBudget budget = budgetRepository.findWithLockByCampaignId(commission.getCampaignId())
                .orElseThrow(() -> new IllegalStateException(
                        "Budget absent pour la campagne " + commission.getCampaignId()));
        budget.release(commission.getAmount(), smallestCommission(campaign));

        // INFO (brief 3). Le motif ("reason") n'est PAS écrit : c'est un texte libre de la marque,
        // il peut contenir des données personnelles (nom d'un client, e-mail...).
        log.info("Commission rejected commissionId={} campaignId={} advertiserId={} released={}",
                commissionId, commission.getCampaignId(), advertiserId, commission.getAmount());
        metrics.commissionDecidee(DecisionCommission.REFUSEE);
        return commissionMapper.toResponse(commission);
    }

    // 404 si inconnue, 403 si la campagne n'est pas celle de l'advertiser (anti-IDOR).
    // Verrou sur la ligne : validation et refus simultanés passent l'un après l'autre.
    private Commission lockOwnedCommission(Long advertiserId, Long commissionId) {
        Commission commission = commissionRepository.findWithLockById(commissionId)
                .orElseThrow(() -> new CommissionNotFoundException("Commission introuvable"));
        if (!advertiserId.equals(commission.getAdvertiserId())) {
            log.warn("Ownership check failed commissionId={} callerId={}", commissionId, advertiserId);
            throw new AccessDeniedException("Not the owner of this commission");
        }
        return commission;
    }

    /**
     * Prélève le montant sur le budget de la campagne, sous verrou.
     *
     * @return false si le budget restant ne couvre pas le montant (rien n'est prélevé)
     */
    private boolean reserve(CampaignInfo campaign, BigDecimal amount, Instant now) {
        // 1. La ligne existe (créée à la première commission, à partir du budget de la campagne).
        budgetRepository.createIfAbsent(campaign.id(), campaign.budget());

        // 2. Verrou : deux commissions simultanées de la même campagne passent l'une après
        //    l'autre (scénario 4.3). Le verrou du clic (US3) ne suffit pas : deux ventes
        //    différentes viennent de deux clics différents.
        CampaignBudget budget = budgetRepository.findWithLockByCampaignId(campaign.id())
                .orElseThrow(() -> new IllegalStateException("Budget absent pour la campagne " + campaign.id()));

        boolean reserved = budget.canAfford(amount);
        if (reserved) {
            budget.consume(amount);   // UPDATE au commit (dirty checking)
        }

        // 3. Épuisé = le reste ne couvre plus la plus petite commission possible.
        //    L'événement n'est publié qu'une fois (exhausted_at), et seulement si la
        //    transaction est validée.
        if (budget.markExhaustedIfNeeded(smallestCommission(campaign), now)) {
            eventPublisher.publishEvent(new BudgetExhausted(campaign.id()));
            log.info("Campaign budget exhausted campaignId={} remaining={}", campaign.id(), budget.remaining());
        }

        return reserved;
    }

    // CPA_PERCENT : pourcentage du montant de la vente, arrondi au centime.
    // CPC, CPL, CPA_FIXED : montant fixe de la campagne.
    private static BigDecimal commissionAmount(CampaignInfo campaign, BigDecimal saleAmount) {
        if (CPA_PERCENT.equals(campaign.payoutModel())) {
            return saleAmount.multiply(campaign.payoutValue())
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }
        return campaign.payoutValue();
    }

    private static BigDecimal smallestCommission(CampaignInfo campaign) {
        return CPA_PERCENT.equals(campaign.payoutModel()) ? ONE_CENT : campaign.payoutValue();
    }
}
