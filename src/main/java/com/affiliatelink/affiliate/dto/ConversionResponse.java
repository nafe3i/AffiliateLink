package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.enums.ConversionType;

import java.math.BigDecimal;
import java.time.Instant;

public record ConversionResponse(
        Long id,
        Long campaignId,
        String orderNumber,
        ConversionType type,
        BigDecimal saleAmount,
        Instant createdAt
) {
}
