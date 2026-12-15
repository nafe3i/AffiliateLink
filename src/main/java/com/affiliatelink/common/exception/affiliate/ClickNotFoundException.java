package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.ResourceNotFoundException;

public class ClickNotFoundException extends ResourceNotFoundException {

    public ClickNotFoundException(String message) {
        super("CLICK_NOT_FOUND", message);
    }
}