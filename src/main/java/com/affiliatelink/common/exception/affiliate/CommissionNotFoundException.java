package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.ResourceNotFoundException;

/** Commission inconnue (US5) : 404. */
public class CommissionNotFoundException extends ResourceNotFoundException {

    public CommissionNotFoundException(String message) {
        super("COMMISSION_NOT_FOUND", message);
    }
}
