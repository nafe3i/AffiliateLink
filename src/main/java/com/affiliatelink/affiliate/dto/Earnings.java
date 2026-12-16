package com.affiliatelink.affiliate.dto;

import java.math.BigDecimal;

/**
 * Commissions par statut (US6). Les gains d'un publisher sont « validated » ;
 * « rejected » est affiché à part et n'est jamais compté dans ses gains.
 */
public record Earnings(BigDecimal pending, BigDecimal validated, BigDecimal rejected) {
}
