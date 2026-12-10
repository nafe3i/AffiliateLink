package com.affiliatelink.affiliate.service.impl;

import com.affiliatelink.affiliate.config.ClickProperties;
import com.affiliatelink.affiliate.entity.AffiliateClick;
import com.affiliatelink.affiliate.entity.Participation;
import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;
import com.affiliatelink.affiliate.repository.AffiliateClickRepository;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.affiliate.service.ClickService;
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

/**
 * US2 : clic sur un lien d'affiliation et redirection.
 *
 * <pre>
 * GET /r/{code}  (route publique, aucun token)
 *  1. participation = findByAffiliateCode(code)          introuvable          -> 404
 *  2. participation ACTIVE ?                              sinon                -> 404
 *  3. campagne (via OfferApi) ACTIVE ?                    sinon                -> 404
 *  4. ipHash   = HMAC(IP)                                 l'IP n'est jamais stockée
 *  5. billable = aucun clic facturable (même lien, même ipHash) depuis 10 min
 *  6. enregistrer le clic (clickId = UUID aléatoire)
 *  7. renvoyer landingUrl + ?aff_click_id=&lt;clickId&gt;    le contrôleur répond 302
 * </pre>
 *
 * <p>La redirection a lieu MÊME si le clic n'est pas facturable : le visiteur ne voit aucune
 * différence, seule la ligne enregistrée change (billable = false).</p>
 */
@Service
public class ClickServiceImpl implements ClickService {

    private static final Logger log = LoggerFactory.getLogger(ClickServiceImpl.class);

    /** Nom du paramètre transmis à la page de la marque (exigé par le brief). */
    static final String CLICK_ID_PARAM = "aff_click_id";

    /** Nom du statut actif d'une campagne, tel que CampaignInfo le transmet (String). */
    private static final String CAMPAIGN_ACTIVE = "ACTIVE";

    private final ParticipationRepository participationRepository;
    private final AffiliateClickRepository clickRepository;
    private final OfferApi offerApi;
    private final IpHasher ipHasher;
    private final Duration billableWindow;
    private final Clock clock;

    /**
     * Constructeur utilisé par Spring : l'horloge réelle (UTC).
     *
     * <p>Deux constructeurs -> {@code @Autowired} indique à Spring lequel choisir
     * (même schéma que RefreshTokenServiceImpl).</p>
     */
    @Autowired
    public ClickServiceImpl(ParticipationRepository participationRepository,
                            AffiliateClickRepository clickRepository,
                            OfferApi offerApi,
                            IpHasher ipHasher,
                            ClickProperties properties) {
        this(participationRepository, clickRepository, offerApi, ipHasher, properties,
                Clock.systemUTC());
    }

    /**
     * Constructeur avec horloge injectable.
     *
     * <p><b>Pourquoi un Clock ?</b> Appeler {@code Instant.now()} directement rend le temps
     * incontrôlable : pour tester « le même visiteur revient 2 minutes plus tard », il faudrait
     * attendre 2 vraies minutes. Avec un Clock injecté, un test fournit une horloge fixe
     * ({@code Clock.fixed(...)}) puis la décale ({@code Clock.offset(...)}).</p>
     */
    ClickServiceImpl(ParticipationRepository participationRepository,
                     AffiliateClickRepository clickRepository,
                     OfferApi offerApi,
                     IpHasher ipHasher,
                     ClickProperties properties,
                     Clock clock) {
        this.participationRepository = participationRepository;
        this.clickRepository = clickRepository;
        this.offerApi = offerApi;
        this.ipHasher = ipHasher;
        this.billableWindow = properties.billableWindow();
        this.clock = clock;
    }

    @Override
    @Transactional // écrit en base (le clic) : transaction en lecture-écriture
    public URI registerClick(String affiliateCode, String ipAddress) {

        // 1. Le lien existe-t-il ? (Optional -> orElseThrow : aucun null à gérer)
        Participation participation = participationRepository
                .findByAffiliateCode(affiliateCode)
                .orElseThrow(() -> new AffiliateLinkNotFoundException(
                        "Lien d'affiliation introuvable"));

        // 2. La participation peut être désactivée (US8 : campagne pausée ou archivée).
        if (participation.getStatusParticipation() != ParticipationStatus.ACTIVE) {
            throw new AffiliateLinkNotFoundException("Ce lien d'affiliation n'est plus actif");
        }

        // 3. Une seule requête vers offre : CampaignInfo donne à la fois le statut et la landingUrl.
        //    On ne réutilise pas requiredActiveCampaign : elle répondrait 409, alors qu'un visiteur
        //    doit recevoir 404 (il ne peut rien corriger).
        CampaignInfo campaign = offerApi.getCampaign(participation.getCampaignId());
        if (!CAMPAIGN_ACTIVE.equals(campaign.status())) {
            throw new AffiliateLinkNotFoundException("Ce lien d'affiliation n'est plus actif");
        }

        // 4. L'IP en clair s'arrête ici : seule l'empreinte va en base (et jamais dans les logs).
        String ipHash = ipHasher.hash(ipAddress);

        // 5. Règle des 10 minutes. "now" vient de l'horloge injectée (testable).
        Instant now = Instant.now(clock);
        boolean alreadyBilled = clickRepository
                .existsByParticipationIdAndIpHashAndBillableTrueAndCreatedAtAfter(
                        participation.getId(), ipHash, now.minus(billableWindow));
        boolean billable = !alreadyBilled;

        // 6. Chaque clic est enregistré, facturable ou non. Le constructeur tire le clickId (UUID).
        AffiliateClick click = clickRepository.save(new AffiliateClick(
                participation.getId(), participation.getCampaignId(), ipHash, billable, now));

        log.debug("Click registered participationId={} campaignId={} billable={}",
                participation.getId(), participation.getCampaignId(), billable);

        // 7. Destination = landingUrl de l'offre + ?aff_click_id=... (ou &aff_click_id=... si
        //    l'URL a déjà des paramètres : UriComponentsBuilder s'en occupe).
        //    build(true) = « l'URL est déjà encodée » : on ne ré-encode pas ses %XX
        //    (sinon %20 deviendrait %2520). L'UUID ne contient que [0-9a-f-], rien à encoder.
        //    La destination vient TOUJOURS de l'offre en base, jamais de la requête :
        //    pas de redirection ouverte (open redirect) possible.
        return UriComponentsBuilder.fromUriString(campaign.landingUrl())
                .queryParam(CLICK_ID_PARAM, click.getClickId())
                .build(true)
                .toUri();
    }
}
