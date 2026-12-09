package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.BusinessConflictException;

public class PublisherNotActiveException extends BusinessConflictException {
    public PublisherNotActiveException(String message) {
        super("PUBLISHER_NOT_ACTIVE",message);
    }
}
