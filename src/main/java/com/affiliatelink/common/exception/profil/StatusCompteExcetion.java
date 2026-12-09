package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.BusinessConflictException;

/**
 * Transition de statut impossible depuis le statut actuel du profil (409).
 */
public class StatusCompteExcetion extends BusinessConflictException {

    public StatusCompteExcetion(String message) {
        super("PROFILE_STATUS_INVALID", message);
    }
}
