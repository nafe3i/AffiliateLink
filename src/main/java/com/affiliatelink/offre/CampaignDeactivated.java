package com.affiliatelink.offre;

/**
 * Une campagne vient de quitter le statut ACTIVE : mise en pause ou terminée (US8).
 *
 * <p>Publié par offre quelle que soit la cause : décision de l'advertiser, budget épuisé,
 * suspension de l'advertiser, ou remplacement par une autre campagne de la même offre.
 * Écouté par affiliate, qui désactive les participations : leurs liens ne redirigent plus.</p>
 *
 * <p>Dans le package racine d'offre : c'est son API publique, comme {@code ProfileSuspended}
 * pour profile. affiliate dépend déjà d'offre ; aucun cycle.</p>
 */
public record CampaignDeactivated(Long campaignId) {
}
