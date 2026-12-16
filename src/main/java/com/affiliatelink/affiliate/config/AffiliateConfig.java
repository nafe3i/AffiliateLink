package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration du module affiliate.
 *
 * <p>{@code @EnableConfigurationProperties} enregistre {@link ClickProperties} et {@link PostbackProperties} comme beans :
 * on peut ensuite les injecter dans n'importe quel composant du module (IpHasher, ClickServiceImpl, PostbackServiceImpl).</p>
 *
 * <p>{@link PostbackRateLimitProperties} : limite de débit du postback (US7).</p>
 */
@Configuration
@EnableConfigurationProperties({ClickProperties.class, PostbackProperties.class, PostbackRateLimitProperties.class})
public class AffiliateConfig {
}
