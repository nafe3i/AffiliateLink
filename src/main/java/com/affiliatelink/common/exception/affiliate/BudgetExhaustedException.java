package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessConflictException;

/** Le budget restant de la campagne ne couvre pas la commission (US4, scénario 4.3) : 409. */
public class BudgetExhaustedException extends BusinessConflictException {

    public BudgetExhaustedException(String message) {
        super("BUDGET_EXHAUSTED", message);
    }
}
