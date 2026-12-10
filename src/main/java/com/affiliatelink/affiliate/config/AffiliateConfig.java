package com.affiliatelink.affiliate.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration du module affiliate.
 *
 * <p>{@code @EnableConfigurationProperties} enregistre {@link ClickProperties} comme bean :
 * on peut ensuite l'injecter dans n'importe quel composant du module (IpHasher, ClickServiceImpl).</p>
 */
@Configuration
@EnableConfigurationProperties(ClickProperties.class)
public class AffiliateConfig {
}
