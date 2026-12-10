package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

public class ParticipationAlreadyExistsException extends BusinessConflictException {

    public ParticipationAlreadyExistsException(String message) {
        super("PARTICIPATION_ALREADY_EXISTS", message);
    }
}