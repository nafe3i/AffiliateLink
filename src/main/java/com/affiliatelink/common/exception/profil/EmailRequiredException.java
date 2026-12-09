package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.BusinessValidationException;

/**
 * E-mail absent (400).
 */
public class EmailRequiredException extends BusinessValidationException {

    public EmailRequiredException(String message) {
        super("EMAIL_REQUIRED", message);
    }
}
