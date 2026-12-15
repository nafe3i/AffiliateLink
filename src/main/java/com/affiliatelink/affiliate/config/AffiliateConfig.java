package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration du module affiliate.
 *
 * <p>{@code @EnableConfigurationProperties} enregistre {@link ClickProperties} et {@link PostbackProperties} comme beans :
 * on peut ensuite les injecter dans n'importe quel composant du module (IpHasher, ClickServiceImpl, PostbackServiceImpl).</p>
 */
@Configuration
@EnableConfigurationProperties({ClickProperties.class, PostbackProperties.class})
public class AffiliateConfig {
}
