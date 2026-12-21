package com.affiliatelink.offre.observability;

/**
 * Valeurs du tag "cause" de affiliate.campagnes.pauses (brief 3, US5).
 *
 * <p>Seules les pauses AUTOMATIQUES sont comptées. Une pause demandée par la marque
 * elle-même (changement de statut) n'est pas un signal à surveiller.</p>
 */
public enum CausePause {

    BUDGET_EPUISE, ADVERTISER_SUSPENDU;

    /** En minuscules comme dans le brief : "budget_epuise". */
    public String value() {
        return name().toLowerCase();
    }
}
