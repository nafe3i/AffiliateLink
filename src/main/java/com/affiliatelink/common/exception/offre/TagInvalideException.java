package com.affiliatelink.common.exception.offre;

import com.affiliatelink.common.exception.BusinessValidationException;

/**
 * Tag invalide (400).
 */
public class TagInvalideException extends BusinessValidationException {

    public TagInvalideException(String message) {
        super("TAG_INVALID", message);
    }
}
