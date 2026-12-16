package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Limite de débit du postback (US7), clés "affiliatelink.postback.rate-limit.*".
 *
 * @param maxRequests nombre de déclarations acceptées par advertiser et par fenêtre
 * @param window      durée de la fenêtre (1 minute dans le brief)
 */
@ConfigurationProperties(prefix = "affiliatelink.postback.rate-limit")
public record PostbackRateLimitProperties(int maxRequests, Duration window) {

    public PostbackRateLimitProperties {
        if (maxRequests < 1) {
            throw new IllegalArgumentException("affiliatelink.postback.rate-limit.max-requests doit être >= 1");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("affiliatelink.postback.rate-limit.window doit être > 0");
        }
    }
}
