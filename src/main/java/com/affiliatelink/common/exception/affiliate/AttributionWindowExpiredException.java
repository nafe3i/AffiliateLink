package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

/** Le clic est trop ancien pour être rémunéré (US3) : 409. */
public class AttributionWindowExpiredException extends BusinessConflictException {

    public AttributionWindowExpiredException(String message) {
        super("ATTRIBUTION_WINDOW_EXPIRED", message);
    }
}
