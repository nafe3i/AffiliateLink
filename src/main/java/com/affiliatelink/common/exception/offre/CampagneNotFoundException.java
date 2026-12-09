package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.ResourceNotFoundException;

/**
 * Campagne introuvable (404).
 */
public class CampagneNotFoundException extends ResourceNotFoundException {

    public CampagneNotFoundException(String message) {
        super("CAMPAGNE_NOT_FOUND", message);
    }
}
