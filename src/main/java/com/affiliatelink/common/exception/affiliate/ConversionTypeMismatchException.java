package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

/** Le type déclaré (SALE, LEAD) ne correspond pas au modèle de la campagne (US3) : 409. */
public class ConversionTypeMismatchException extends BusinessConflictException {

    public ConversionTypeMismatchException(String message) {
        super("CONVERSION_TYPE_MISMATCH", message);
    }
}
