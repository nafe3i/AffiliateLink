package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessValidationException;

/** Campagne CPA_PERCENT : sans montant de vente, la commission est incalculable (US3) : 400. */
public class SaleAmountRequiredException extends BusinessValidationException {

    public SaleAmountRequiredException(String message) {
        super("SALE_AMOUNT_REQUIRED", message);
    }
}
