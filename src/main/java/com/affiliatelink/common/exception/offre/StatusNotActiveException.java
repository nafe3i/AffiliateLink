package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessConflictException;

/**
 * L'advertiser n'est pas actif (409).
 */
public class StatusNotActiveException extends BusinessConflictException {

    public StatusNotActiveException(String message) {
        super("ADVERTISER_NOT_ACTIVE", message);
    }
}
