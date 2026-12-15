package com.affiliatelink.common.events;

/**
 * Le budget d'une campagne ne couvre plus aucune commission (US4).
 *
 * <p>Publié par affiliate, écouté par offre (US8 : la campagne passe en pause).
 * Placé dans common, et non dans affiliate : offre dépendrait sinon d'affiliate, qui dépend
 * déjà d'offre (cycle interdit par Spring Modulith).</p>
 *
 * @param campaignId la campagne dont le budget est épuisé
 */
public record BudgetExhausted(Long campaignId) {
}
