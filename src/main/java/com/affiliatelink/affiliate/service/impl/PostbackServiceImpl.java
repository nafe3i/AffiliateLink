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
import com.affiliatelink.affiliate.observability.AffiliateMetrics;
import com.affiliatelink.affiliate.observability.PostbackRaison;
import com.affiliatelink.affiliate.observability.PostbackTracing;
import com.affiliatelink.affiliate.observability.PostbackResultat;
import com.affiliatelink.affiliate.mapper.ConversionMapper;
import com.affiliatelink.affiliate.repository.AffiliateClickRepository;
import com.affiliatelink.affiliate.repository.ConversionRepository;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.service.CommissionService;
import com.affiliatelink.affiliate.service.PostbackService;
import com.affiliatelink.common.exception.affiliate.AttributionWindowExpiredException;
import com.affiliatelink.common.exception.affiliate.BudgetExhaustedException;
import com.affiliatelink.common.exception.affiliate.ClickNotFoundException;
import com.affiliatelink.common.exception.affiliate.ConversionTypeMismatchException;
import com.affiliatelink.common.exception.affiliate.OrderAlreadyDeclaredException;
import com.affiliatelink.common.exception.affiliate.SaleAmountRequiredException;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import io.micrometer.core.instrument.Timer;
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
    private final AffiliateMetrics metrics;
    private final PostbackTracing tracing;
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
                               AffiliateMetrics metrics,
                               PostbackTracing tracing,
                               PostbackProperties properties) {
        this(clickRepository, conversionRepository, conversionMapper, commissionMapper, participationRepository,
                commissionService, offerApi, metrics, tracing, properties, Clock.systemUTC());
    }

    // Horloge injectable, pour les tests (même schéma que ClickServiceImpl).
    PostbackServiceImpl(AffiliateClickRepository clickRepository,
                        ConversionRepository conversionRepository,
                        ConversionMapper conversionMapper,
                        CommissionMapper commissionMapper,
                        ParticipationRepository participationRepository,
                        CommissionService commissionService,
                        OfferApi offerApi,
                        AffiliateMetrics metrics,
                        PostbackTracing tracing,
                        PostbackProperties properties,
                        Clock clock) {
        this.clickRepository = clickRepository;
        this.conversionRepository = conversionRepository;
        this.conversionMapper = conversionMapper;
        this.commissionMapper = commissionMapper;
        this.participationRepository = participationRepository;
        this.commissionService = commissionService;
        this.offerApi = offerApi;
        this.metrics = metrics;
        this.tracing = tracing;
        this.attributionWindow = properties.attributionWindow();
        this.clock = clock;
    }

    @Override
    @Transactional
    public PostbackResult declareConversion(Long advertiserId, PostbackRequest request) {
        // US5 : chronomètre démarré avant toute règle ; arrêté à la décision, avec son issue.
        Timer.Sample sample = metrics.startPostback();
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
            recordDecision(sample, PostbackResultat.DOUBLON, PostbackRaison.AUCUNE, advertiserId, request,
                    existing.get().getCampaignId());
            Optional<Commission> commission = commissionService.findForConversion(existing.get().getId());
            return new PostbackResult(toResponse(existing.get(), commission), false);
        }

        // 3. Le clic existe-t-il ?
        if (lockedClick.isEmpty()) {
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.CLIC_INCONNU, advertiserId, request, null);
            throw new ClickNotFoundException("Clic introuvable");
        }
        AffiliateClick click = lockedClick.get();

        // 4. La campagne du clic appartient-elle à la marque qui déclare ? (anti-IDOR)
        //    WARN et non INFO : ce n'est pas une erreur de saisie, c'est une marque qui tente
        //    de déclarer sur le clic d'une autre. La sécurité doit pouvoir le repérer.
        CampaignInfo campaign = offerApi.getCampaign(click.getCampaignId());
        if (!advertiserId.equals(campaign.advertiserId())) {
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.AUTRE_MARQUE, advertiserId, request, campaign.id());
            throw new AccessDeniedException("Not the owner of this campaign");
        }

        // 5. Le clic est-il dans la fenêtre d'attribution ?
        Instant now = Instant.now(clock);
        if (click.getCreatedAt().plus(attributionWindow).isBefore(now)) {
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.FENETRE_DEPASSEE, advertiserId, request, campaign.id());
            throw new AttributionWindowExpiredException("Le clic a dépassé la fenêtre d'attribution");
        }

        // 6. Ce que la marque déclare est-il ce que la campagne rémunère ?
        if (!matchesPayoutModel(request.type(), campaign.payoutModel())) {
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.TYPE_INCOMPATIBLE, advertiserId, request, campaign.id());
            throw new ConversionTypeMismatchException(
                    "Le type déclaré ne correspond pas au modèle de rémunération de la campagne");
        }
        if (CPA_PERCENT.equals(campaign.payoutModel()) && request.saleAmount() == null) {
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.TYPE_INCOMPATIBLE, advertiserId, request, campaign.id());
            throw new SaleAmountRequiredException(
                    "Le montant de la vente est obligatoire pour une campagne au pourcentage");
        }

        // 7. Numéro déjà utilisé pour une AUTRE déclaration (autre clic, type ou montant).
        //    Classé "doublon" : le brief n'a pas de raison dédiée, et c'est bien un numéro
        //    de commande déjà connu (la réponse 409 dit au client que les données diffèrent).
        if (existing.isPresent()) {
            recordDecision(sample, PostbackResultat.DOUBLON, PostbackRaison.AUCUNE, advertiserId, request, campaign.id());
            throw new OrderAlreadyDeclaredException(
                    "Ce numéro de commande a déjà été déclaré avec d'autres informations");
        }

        // 8. La contrainte UNIQUE (advertiser_id, order_number) de V11 reste le dernier filet.
        Conversion saved = conversionRepository.save(new Conversion(
                click.getId(), click.getCampaignId(), advertiserId, orderNumber,
                request.type(), request.saleAmount(), now));

        // 9. US4 : la commission du publisher, prélevée sur le budget sous verrou.
        //    Budget insuffisant : 409, et la conversion est annulée avec la transaction.
        Long publisherId = participationRepository.findById(click.getParticipationId())
                .map(Participation::getPublisherId)
                .orElseThrow(() -> new IllegalStateException(
                        "Participation absente pour le clic " + click.getId()));
        Optional<Commission> commission;
        try {
            commission = commissionService.createForConversion(saved, publisherId, campaign);
        } catch (BudgetExhaustedException e) {
            // On journalise puis on RELANCE : le handler construit toujours la réponse 409,
            // et la transaction annule toujours la conversion. Le log ajoute seulement le contexte.
            recordDecision(sample, PostbackResultat.REFUSE, PostbackRaison.BUDGET_EPUISE, advertiserId, request, campaign.id());
            throw e;
        }

        // Journalisé à la fin, quand tout a réussi : un "accepte" écrit avant l'étape 9
        // mentirait si le budget refusait ensuite la commission.
        log.info("Postback accepted resultat={} raison={} conversionId={} clickId={} advertiserId={} campaignId={} orderNumber={} type={}",
                PostbackResultat.ACCEPTE.value(), PostbackRaison.AUCUNE, saved.getId(), request.clickId(),
                advertiserId, campaign.id(), sanitize(orderNumber), saved.getType());
        metrics.postbackTraite(sample, PostbackResultat.ACCEPTE, PostbackRaison.AUCUNE);
        tracing.decision(PostbackResultat.ACCEPTE, PostbackRaison.AUCUNE, advertiserId, campaign.id());

        return new PostbackResult(toResponse(saved, commission), true);
    }

    /**
     * Une ligne de log et une mesure par décision non acceptée : c'est ce que lit le support quand une marque
     * demande « pourquoi ma vente n'apparaît pas ? ».
     *
     * <p>Écrit ICI et non dans GlobalExceptionHandler : seul le service connaît le clic,
     * la campagne et le numéro de commande au moment de la décision ("log where you have the context").
     * Aucune donnée personnelle : des identifiants techniques et le numéro de commande de la marque.</p>
     *
     * @param campaignId null quand le clic est inconnu (on ne connaît pas encore la campagne)
     */
    private void recordDecision(Timer.Sample sample, PostbackResultat resultat, PostbackRaison raison,
                                Long advertiserId, PostbackRequest request, Long campaignId) {
        // Les trois piliers au même endroit, avec les MÊMES mots (resultat, raison) :
        // la métrique dit "combien et en combien de temps", le log dit "lequel",
        // la trace dit "où le temps est passé" pour cette requête-là (US6).
        metrics.postbackTraite(sample, resultat, raison);
        tracing.decision(resultat, raison, advertiserId, campaignId);
        String format = "Postback {} resultat={} raison={} clickId={} advertiserId={} campaignId={} orderNumber={} type={}";
        Object[] args = {resultat == PostbackResultat.DOUBLON ? "duplicate" : "refused",
                resultat.value(), raison, request.clickId(), advertiserId, campaignId,
                sanitize(request.orderNumber()), request.type()};
        if (raison == PostbackRaison.AUTRE_MARQUE) {
            log.warn(format, args);
        } else {
            log.info(format, args);
        }
    }

    /**
     * Le numéro de commande est un texte libre envoyé par la marque. S'il contenait un retour à la
     * ligne, il pourrait fabriquer une fausse ligne de log (injection de logs, CWE-117).
     * On remplace donc les retours à la ligne avant de l'écrire.
     */
    private static String sanitize(String value) {
        return value == null ? null : value.replaceAll("[\\r\\n]", "_");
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
