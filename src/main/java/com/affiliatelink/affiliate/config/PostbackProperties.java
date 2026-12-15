package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Réglages du postback (US3), liés aux clés "affiliatelink.postback.*" de application.properties.
 *
 * @param attributionWindow âge maximal d'un clic pour qu'une vente lui soit attribuée
 */
@ConfigurationProperties(prefix = "affiliatelink.postback")
public record PostbackProperties(Duration attributionWindow) {
}
