package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;

import java.time.Instant;


public record ParticipationResponse(
        Long id,
        Long campaignId,
        String affiliateCode,
        ParticipationStatus status,
        Instant createdAt
) {

}