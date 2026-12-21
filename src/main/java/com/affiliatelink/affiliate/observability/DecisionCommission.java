package com.affiliatelink.affiliate.observability;

/** Valeurs du tag "decision" de affiliate.commissions.decisions (brief 3, US5). */
public enum DecisionCommission {

    VALIDEE, REFUSEE;

    /** En minuscules comme dans le brief : "validee". */
    public String value() {
        return name().toLowerCase();
    }
}
