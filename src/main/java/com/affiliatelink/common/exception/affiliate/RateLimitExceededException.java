package com.affiliatelink.common.exception.affiliate;

import com.affiliatelink.common.exception.BusinessException;

/**
 * US7 : l'advertiser a dépassé sa limite de déclarations (429 + en-tête Retry-After).
 */
public class RateLimitExceededException extends BusinessException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super("RATE_LIMIT_EXCEEDED",
                "Trop de déclarations : réessayer dans " + retryAfterSeconds + " seconde(s)");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
