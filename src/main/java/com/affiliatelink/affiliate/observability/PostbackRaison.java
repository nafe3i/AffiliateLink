package com.affiliatelink.affiliate.observability;

/**
 * Raison d'un refus de postback (brief 3), valeurs reprises telles quelles du brief.
 *
 * <p>C'est la réponse à la question d'une marque : « pourquoi ma vente n'apparaît pas ? ».
 * Même usage que {@link PostbackResultat} : logs (US3) puis tag "raison" de la métrique (US5).</p>
 */
public enum PostbackRaison {

    /** Le clickId déclaré n'existe pas. */
    CLIC_INCONNU,

    /** Le clic appartient à la campagne d'une autre marque (tentative d'IDOR). */
    AUTRE_MARQUE,

    /** Le clic est plus ancien que la fenêtre d'attribution (30 jours). */
    FENETRE_DEPASSEE,

    /**
     * La déclaration ne correspond pas à la campagne : type différent du modèle de rémunération,
     * ou montant absent pour une campagne au pourcentage.
     */
    TYPE_INCOMPATIBLE,

    /** Plus assez de budget pour payer la commission : la conversion est annulée. */
    BUDGET_EPUISE,

    /** Pas de refus (déclaration acceptée ou doublon). */
    AUCUNE
}
