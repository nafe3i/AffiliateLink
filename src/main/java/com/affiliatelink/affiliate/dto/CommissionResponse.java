package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.enums.CommissionStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CommissionResponse(
        Long id,
        Long campaignId,
        Long publisherId,
        BigDecimal amount,
        CommissionStatus status,
        String rejectionReason,
        Instant createdAt,
        Instant decidedAt
) {
}
