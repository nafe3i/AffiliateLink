package com.affiliatelink.offre;

/**
 * Une campagne repasse au statut ACTIVE (US8).
 *
 * <p>Écouté par affiliate, qui réactive les participations désactivées : les liens déjà publiés
 * par les publishers fonctionnent de nouveau, sans nouvelle inscription.</p>
 */
public record CampaignActivated(Long campaignId) {
}
