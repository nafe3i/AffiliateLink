package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessValidationException;

/**
 * Donnée d'offre invalide (400).
 */
public class OffreNotValideException extends BusinessValidationException {

    public OffreNotValideException(String message) {
        super("OFFRE_INVALID", message);
    }
}
