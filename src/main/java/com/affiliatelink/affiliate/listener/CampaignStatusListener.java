package com.affiliatelink.affiliate.listener;

import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;
import com.affiliatelink.affiliate.repository.ParticipationRepository;
import com.affiliatelink.offre.CampaignActivated;
import com.affiliatelink.offre.CampaignDeactivated;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * US8 : affiliate suit le statut des campagnes publié par offre.
 *
 * <ul>
 *     <li>campagne arrêtée (pause, fin, budget épuisé, advertiser suspendu) : ses participations
 *     passent INACTIVE, leurs liens répondent 404 ;</li>
 *     <li>campagne réactivée : ses participations repassent ACTIVE, les liens déjà publiés
 *     fonctionnent de nouveau.</li>
 * </ul>
 *
 * <p>Clics, conversions et commissions ne sont jamais touchés : l'historique reste visible.</p>
 *
 * <p>Idempotent : une seule requête UPDATE filtrée sur l'ancien statut ; un événement reçu deux
 * fois ne modifie aucune ligne la seconde fois.</p>
 */
@Component
@RequiredArgsConstructor
public class CampaignStatusListener {

    private static final Logger log = LoggerFactory.getLogger(CampaignStatusListener.class);

    private final ParticipationRepository participationRepository;

    @ApplicationModuleListener
    public void on(CampaignDeactivated event) {
        int updated = participationRepository.updateStatusByCampaign(
                event.campaignId(), ParticipationStatus.ACTIVE, ParticipationStatus.INACTIVE);
        log.info("Participations deactivated campaignId={} count={}", event.campaignId(), updated);
    }

    @ApplicationModuleListener
    public void on(CampaignActivated event) {
        int updated = participationRepository.updateStatusByCampaign(
                event.campaignId(), ParticipationStatus.INACTIVE, ParticipationStatus.ACTIVE);
        log.info("Participations reactivated campaignId={} count={}", event.campaignId(), updated);
    }
}
