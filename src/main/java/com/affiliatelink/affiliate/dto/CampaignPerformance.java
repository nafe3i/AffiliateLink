package com.affiliatelink.affiliate.dto;

import java.math.BigDecimal;

/**
 * Tableau de bord de l'advertiser : une ligne par campagne (US6).
 *
 * @param consumed montant engagé sur le budget (commissions en attente + validées)
 */
public record CampaignPerformance(
        Long campaignId,
        String name,
        String status,
        String payoutModel,
        ClickStats clicks,
        long conversions,
        Earnings commissions,
        BigDecimal budget,
        BigDecimal consumed,
        BigDecimal remaining
) {
}
