package com.affiliatelink.affiliate.dto;

/** Clics d'une participation ou d'une campagne (US6). */
public record ClickStats(long total, long billable, long nonBillable) {

    public static ClickStats of(long total, long billable) {
        return new ClickStats(total, billable, total - billable);
    }
}
