package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

/** Numéro de commande déjà déclaré, mais avec d'autres informations (US3) : 409. */
public class OrderAlreadyDeclaredException extends BusinessConflictException {

    public OrderAlreadyDeclaredException(String message) {
        super("ORDER_ALREADY_DECLARED", message);
    }
}
