package com.affiliatelink.affiliate.dto;

import com.affiliatelink.affiliate.entity.enums.ParticipationStatus;

/** Tableau de bord du publisher : une ligne par participation (US6). */
public record ParticipationPerformance(
        Long participationId,
        Long campaignId,
        String campaignName,
        String affiliateCode,
        ParticipationStatus status,
        ClickStats clicks,
        long conversions,
        Earnings earnings
) {
}
