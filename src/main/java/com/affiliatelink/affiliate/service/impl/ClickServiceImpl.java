package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.config.ClickProperties;
import com.affiliatelink.affiliate.entity.AffiliateClick;
import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;
import com.affiliatelink.affiliate.observability.AffiliateMetrics;
import com.affiliatelink.affiliate.repository.AffiliateClickRepository;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.service.ClickService;
import com.affiliatelink.affiliate.service.CommissionService;
import com.affiliatelink.common.exception.affiliate.AffiliateLinkNotFoundException;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.OfferApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;


@Service
public class ClickServiceImpl implements ClickService {

    private static final Logger log = LoggerFactory.getLogger(ClickServiceImpl.class);

    static final String CLICK_ID_PARAM = "aff_click_id";

    private static final String CAMPAIGN_ACTIVE = "ACTIVE";

    private static final String CPC = "CPC";

    private final ParticipationRepository participationRepository;
    private final AffiliateClickRepository clickRepository;
    private final OfferApi offerApi;
    private final IpHasher ipHasher;
    private final CommissionService commissionService;
    private final AffiliateMetrics metrics;
    private final Duration billableWindow;
    private final Clock clock;


    @Autowired
    public ClickServiceImpl(ParticipationRepository participationRepository,
                            AffiliateClickRepository clickRepository,
                            OfferApi offerApi,
                            IpHasher ipHasher,
                            CommissionService commissionService,
                            AffiliateMetrics metrics,
                            ClickProperties properties) {
        this(participationRepository, clickRepository, offerApi, ipHasher, commissionService, metrics, properties,
                Clock.systemUTC());
    }


    ClickServiceImpl(ParticipationRepository participationRepository,
                     AffiliateClickRepository clickRepository,
                     OfferApi offerApi,
                     IpHasher ipHasher,
                     CommissionService commissionService,
                     AffiliateMetrics metrics,
                     ClickProperties properties,
                     Clock clock) {
        this.participationRepository = participationRepository;
        this.clickRepository = clickRepository;
        this.offerApi = offerApi;
        this.ipHasher = ipHasher;
        this.commissionService = commissionService;
        this.metrics = metrics;
        this.billableWindow = properties.billableWindow();
        this.clock = clock;
    }

    @Override
    @Transactional // écrit en base (le clic) : transaction en lecture-écriture
    public URI registerClick(String affiliateCode, String ipAddress) {

        Participation participation = participationRepository
                .findByAffiliateCode(affiliateCode)
                .orElseThrow(() -> new AffiliateLinkNotFoundException(
                        "Lien d'affiliation introuvable"));

        if (participation.getStatusParticipation() != ParticipationStatus.ACTIVE) {
            throw new AffiliateLinkNotFoundException("Ce lien d'affiliation n'est plus actif");
        }


        CampaignInfo campaign = offerApi.getCampaign(participation.getCampaignId());
        if (!CAMPAIGN_ACTIVE.equals(campaign.status())) {
            throw new AffiliateLinkNotFoundException("Ce lien d'affiliation n'est plus actif");
        }

        String ipHash = ipHasher.hash(ipAddress);

        Instant now = Instant.now(clock);
        boolean alreadyBilled = clickRepository
                .existsByParticipationIdAndIpHashAndBillableTrueAndCreatedAtAfter(
                        participation.getId(), ipHash, now.minus(billableWindow));
        boolean billable = !alreadyBilled;

        AffiliateClick click = clickRepository.save(new AffiliateClick(
                participation.getId(), participation.getCampaignId(), ipHash, billable, now));

        log.debug("Click registered participationId={} campaignId={} billable={}",
                participation.getId(), participation.getCampaignId(), billable);
        // US5 (brief 3) : un compteur, pas un log INFO par clic. Le volume des clics est énorme ;
        // la question "combien, et quelle part est facturable ?" est une question de métrique.
        metrics.clicEnregistre(billable);

        // US4 : en CPC, chaque clic facturable crée une commission, dans la même transaction.
        // Budget épuisé : pas de commission, mais le visiteur est quand même redirigé.
        if (billable && CPC.equals(campaign.payoutModel())) {
            commissionService.createForClick(click, participation.getPublisherId(), campaign);
        }

        return UriComponentsBuilder.fromUriString(campaign.landingUrl())
                .queryParam(CLICK_ID_PARAM, click.getClickId())
                .build(true)
                .toUri();
    }
}
