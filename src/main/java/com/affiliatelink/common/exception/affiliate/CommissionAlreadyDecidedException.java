package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

/** Commission déjà validée ou refusée : son statut ne change plus (US5) : 409. */
public class CommissionAlreadyDecidedException extends BusinessConflictException {

    public CommissionAlreadyDecidedException(String message) {
        super("COMMISSION_ALREADY_DECIDED", message);
    }
}
