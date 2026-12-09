package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.ResourceNotFoundException;

/**
 * Offre introuvable (404).
 */
public class OffreNotFoundException extends ResourceNotFoundException {

    public OffreNotFoundException(String message) {
        super("OFFRE_NOT_FOUND", message);
    }
}
