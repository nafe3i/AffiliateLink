package com.affiliatelink.affiliate.repository.projection;

import com.affiliatelink.affiliate.entity.enums.CommissionStatus;

import java.math.BigDecimal;

/**
 * Résultat d'agrégation (US6) : somme des commissions d'une campagne pour un statut.
 */
public record CommissionTotal(Long campaignId, CommissionStatus status, BigDecimal amount) {
}
