package com.affiliatelink.affiliate.observability;

/**
 * Valeurs du tag "modele" de affiliate.commissions (brief 3, US5).
 *
 * <p>Le brief compte par famille : CPC, CPL, CPA. Les deux variantes du CPA
 * (montant fixe et pourcentage) sont regroupées : la cardinalité reste à 3.</p>
 */
public enum ModeleCommission {

    CPC, CPL, CPA;

    /**
     * Traduit le modèle de rémunération d'une campagne (CampaignInfo.payoutModel).
     *
     * @throws IllegalArgumentException modèle inconnu : mieux vaut échouer qu'inventer un tag
     */
    public static ModeleCommission fromPayoutModel(String payoutModel) {
        return switch (payoutModel) {
            case "CPC" -> CPC;
            case "CPL" -> CPL;
            case "CPA_FIXED", "CPA_PERCENT" -> CPA;
            default -> throw new IllegalArgumentException("Modèle de rémunération inconnu : " + payoutModel);
        };
    }
}
