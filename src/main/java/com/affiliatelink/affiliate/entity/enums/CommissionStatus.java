package com.affiliatelink.affiliate.entity.enums;

/**
 * Cycle de vie d'une commission (brief : EN_ATTENTE, VALIDEE, REFUSEE).
 * Une commission naît PENDING (US4) ; l'advertiser la valide ou la refuse (US5).
 */
public enum CommissionStatus {
    PENDING,
    VALIDATED,
    REJECTED
}
