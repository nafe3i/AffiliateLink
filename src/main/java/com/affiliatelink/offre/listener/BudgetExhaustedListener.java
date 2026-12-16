package com.affiliatelink.offre.listener;

import com.affiliatelink.common.events.BudgetExhausted;
import com.affiliatelink.offre.service.CampagneService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * US8 : le budget d'une campagne est épuisé (publié par affiliate) -> offre la met en pause.
 *
 * <p>{@code @ApplicationModuleListener} : après le commit de la transaction qui a publié
 * l'événement, de façon asynchrone, dans une nouvelle transaction. L'événement est enregistré
 * (table event_publication) : si ce traitement échoue, il reste marqué incomplet, rien n'est perdu.</p>
 */
@Component
@RequiredArgsConstructor
public class BudgetExhaustedListener {

    private static final Logger log = LoggerFactory.getLogger(BudgetExhaustedListener.class);

    private final CampagneService campagneService;

    @ApplicationModuleListener
    public void on(BudgetExhausted event) {
        log.info("BudgetExhausted event received campaignId={}", event.campaignId());
        campagneService.mettreEnPauseCampagneBudgetEpuise(event.campaignId());
    }
}
