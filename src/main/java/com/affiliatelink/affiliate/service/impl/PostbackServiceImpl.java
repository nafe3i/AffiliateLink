package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.config.PostbackProperties;
import com.affiliatelink.affiliate.dto.CommissionResponse;
import com.affiliatelink.affiliate.dto.ConversionResponse;
import com.affiliatelink.affiliate.dto.PostbackRequest;
import com.affiliatelink.affiliate.dto.PostbackResult;
import com.affiliatelink.affiliate.entity.AffiliateClick;
import com.affiliatelink.affiliate.entity.Commission;
import com.affiliatelink.affiliate.entity.Conversion;
import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.entity.enums.ConversionType;
import com.affiliatelink.affiliate.mapper.CommissionMapper;
import com.affiliatelink.affiliate.mapper.ConversionMapper;
import com.affiliatelink.affiliate.repository.AffiliateClickRepository;
import com.affiliatelink.affiliate.repository.ConversionRepository;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.service.CommissionService;
import com.affiliatelink.affiliate.service.PostbackService;
import com.affiliatelink.common.exception.affiliate.AttributionWindowExpiredException;
import com.affiliatelink.common.exception.affiliate.ClickNotFoundException;
import com.affiliatelink.common.exception.affiliate.ConversionTypeMismatchException;
import com.affiliatelink.common.exception.affiliate.OrderAlreadyDeclaredException;
import com.affiliatelink.common.exception.affiliate.SaleAmountRequiredException;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class PostbackServiceImpl implements PostbackService {

    private static final Logger log = LoggerFactory.getLogger(PostbackServiceImpl.class);

    private static final String CPA_PERCENT = "CPA_PERCENT";

    private final AffiliateClickRepository clickRepository;
    private final ConversionRepository conversionRepository;
    private final ConversionMapper conversionMapper;
    private final CommissionMapper commissionMapper;
    private final ParticipationRepository participationRepository;
    private final CommissionService commissionService;
    private final OfferApi offerApi;
    private final Duration attributionWindow;
    private final Clock clock;

    @Autowired
    public PostbackServiceImpl(AffiliateClickRepository clickRepository,
                               ConversionRepository conversionRepository,
                               ConversionMapper conversionMapper,
                               CommissionMapper commissionMapper,
                               ParticipationRepository participationRepository,
                               CommissionService commissionService,
                               OfferApi offerApi,
                               PostbackProperties properties) {
        this(clickRepository, conversionRepository, conversionMapper, commissionMapper, participationRepository,
                commissionService, offerApi, properties, Clock.systemUTC());
    }

    // Horloge injectable, pour les tests (même schéma que ClickServiceImpl).
    PostbackServiceImpl(AffiliateClickRepository clickRepository,
                        ConversionRepository conversionRepository,
                        ConversionMapper conversionMapper,
                        CommissionMapper commissionMapper,
                        ParticipationRepository participationRepository,
                        CommissionService commissionService,
                        OfferApi offerApi,
                        PostbackProperties properties,
                        Clock clock) {
        this.clickRepository = clickRepository;
        this.conversionRepository = conversionRepository;
        this.conversionMapper = conversionMapper;
        this.commissionMapper = commissionMapper;
        this.participationRepository = participationRepository;
        this.commissionService = commissionService;
        this.offerApi = offerApi;
        this.attributionWindow = properties.attributionWindow();
        this.clock = clock;
    }

    @Override
    @Transactional
    public PostbackResult declareConversion(Long advertiserId, PostbackRequest request) {
        String orderNumber = request.orderNumber().strip();

        // 1. Charger le clic en VERROUILLANT sa ligne : deux déclarations simultanées du même clic
        //    passent l'une après l'autre, et la seconde voit la conversion créée par la première.
        Optional<AffiliateClick> lockedClick = clickRepository.findWithLockByClickId(request.clickId());

        // 2. Idempotence, avant toute autre règle : une déclaration renvoyée répond 200,
        //    même si le clic a dépassé 30 jours entre-temps.
        Optional<Conversion> existing =
                conversionRepository.findByAdvertiserIdAndOrderNumber(advertiserId, orderNumber);
        if (existing.isPresent() && lockedClick.isPresent()
                && isSameDeclaration(existing.get(), lockedClick.get(), request)) {
            Optional<Commission> commission = commissionService.findForConversion(existing.get().getId());
            return new PostbackResult(toResponse(existing.get(), commission), false);
        }

        // 3. Le clic existe-t-il ?
        AffiliateClick click = lockedClick.orElseThrow(
                () -> new ClickNotFoundException("Clic introuvable"));

        // 4. La campagne du clic appartient-elle à la marque qui déclare ? (anti-IDOR)
        CampaignInfo campaign = offerApi.getCampaign(click.getCampaignId());
        if (!advertiserId.equals(campaign.advertiserId())) {
            log.warn("Ownership check failed campaignId={} callerId={}", campaign.id(), advertiserId);
            throw new AccessDeniedException("Not the owner of this campaign");
        }

        // 5. Le clic est-il dans la fenêtre d'attribution ?
        Instant now = Instant.now(clock);
        if (click.getCreatedAt().plus(attributionWindow).isBefore(now)) {
            throw new AttributionWindowExpiredException("Le clic a dépassé la fenêtre d'attribution");
        }

        // 6. Ce que la marque déclare est-il ce que la campagne rémunère ?
        if (!matchesPayoutModel(request.type(), campaign.payoutModel())) {
            throw new ConversionTypeMismatchException(
                    "Le type déclaré ne correspond pas au modèle de rémunération de la campagne");
        }
        if (CPA_PERCENT.equals(campaign.payoutModel()) && request.saleAmount() == null) {
            throw new SaleAmountRequiredException(
                    "Le montant de la vente est obligatoire pour une campagne au pourcentage");
        }

        // 7. Numéro déjà utilisé pour une AUTRE déclaration (autre clic, type ou montant).
        if (existing.isPresent()) {
            throw new OrderAlreadyDeclaredException(
                    "Ce numéro de commande a déjà été déclaré avec d'autres informations");
        }

        // 8. La contrainte UNIQUE (advertiser_id, order_number) de V11 reste le dernier filet.
        Conversion saved = conversionRepository.save(new Conversion(
                click.getId(), click.getCampaignId(), advertiserId, orderNumber,
                request.type(), request.saleAmount(), now));

        log.debug("Conversion registered conversionId={} campaignId={} type={}",
                saved.getId(), saved.getCampaignId(), saved.getType());

        // 9. US4 : la commission du publisher, prélevée sur le budget sous verrou.
        //    Budget insuffisant : 409, et la conversion est annulée avec la transaction.
        Long publisherId = participationRepository.findById(click.getParticipationId())
                .map(Participation::getPublisherId)
                .orElseThrow(() -> new IllegalStateException(
                        "Participation absente pour le clic " + click.getId()));
        Optional<Commission> commission = commissionService.createForConversion(saved, publisherId, campaign);

        return new PostbackResult(toResponse(saved, commission), true);
    }

    // US5 : la réponse porte la commission, pour que la marque puisse la valider ou la refuser.
    private ConversionResponse toResponse(Conversion conversion, Optional<Commission> commission) {
        CommissionResponse commissionResponse = commission.map(commissionMapper::toResponse).orElse(null);
        return conversionMapper.toResponse(conversion).withCommission(commissionResponse);
    }

    private static boolean isSameDeclaration(Conversion existing, AffiliateClick click,
                                             PostbackRequest request) {
        return existing.getAffiliateClickId().equals(click.getId())
                && existing.getType() == request.type()
                && isSameAmount(existing.getSaleAmount(), request.saleAmount());
    }

    // compareTo et non equals : pour BigDecimal, 250 et 250.00 ne sont pas "equals".
    private static boolean isSameAmount(BigDecimal first, BigDecimal second) {
        if (first == null || second == null) {
            return first == second;
        }
        return first.compareTo(second) == 0;
    }

    // CPC : la rémunération se fait au clic, aucune déclaration n'est acceptée.
    private static boolean matchesPayoutModel(ConversionType type, String payoutModel) {
        return switch (payoutModel) {
            case "CPL" -> type == ConversionType.LEAD;
            case "CPA_FIXED", CPA_PERCENT -> type == ConversionType.SALE;
            default -> false;
        };
    }
}
