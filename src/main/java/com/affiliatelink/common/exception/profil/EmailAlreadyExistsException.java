package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.BusinessConflictException;

/**
 * E-mail déjà utilisé par un autre profil (409).
 */
public class EmailAlreadyExistsException extends BusinessConflictException {

    public EmailAlreadyExistsException(String message) {
        super("EMAIL_ALREADY_EXISTS", message);
    }
}
