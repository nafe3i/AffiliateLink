package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessConflictException;

/**
 * Transition de statut impossible depuis le statut actuel de la campagne (409).
 */
public class CampagneStatusConflictException extends BusinessConflictException {

    public CampagneStatusConflictException(String message) {
        super("CAMPAGNE_STATUS_CONFLICT", message);
    }
}
