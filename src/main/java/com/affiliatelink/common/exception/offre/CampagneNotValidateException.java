package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessValidationException;

/**
 * Donnée de campagne invalide (400).
 */
public class CampagneNotValidateException extends BusinessValidationException {

    public CampagneNotValidateException(String message) {
        super("CAMPAGNE_INVALID", message);
    }
}
