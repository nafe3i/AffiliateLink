package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessConflictException;

public class CampagneNotActiveException extends BusinessConflictException {

    public CampagneNotActiveException(String message) {
        super("CAMPAGNE_NOT_ACTIVE", message);
    }
}