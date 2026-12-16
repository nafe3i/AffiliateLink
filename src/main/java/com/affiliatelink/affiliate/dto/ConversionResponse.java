package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.enums.ConversionType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * @param commission la commission créée par cette conversion (US4/US5) : la marque en a
 *                   besoin (son id) pour la valider ou la refuser ensuite
 */
public record ConversionResponse(
        Long id,
        Long campaignId,
        String orderNumber,
        ConversionType type,
        BigDecimal saleAmount,
        Instant createdAt,
        CommissionResponse commission
) {

    public ConversionResponse withCommission(CommissionResponse commission) {
        return new ConversionResponse(id, campaignId, orderNumber, type, saleAmount, createdAt, commission);
    }
}
