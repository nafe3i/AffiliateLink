package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.BusinessConflictException;

/**
 * L'advertiser n'est pas actif (409).
 */
public class AdvertiserNotActiveException extends BusinessConflictException {

    public AdvertiserNotActiveException(String message) {
        super("ADVERTISER_NOT_ACTIVE", message);
    }
}
