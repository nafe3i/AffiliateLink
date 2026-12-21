package com.affiliatelink.affiliate.config;

import com.affiliatelink.affiliate.observability.AffiliateMetrics;
import com.affiliatelink.affiliate.ratelimit.PostbackRateLimitInterceptor;
import com.affiliatelink.affiliate.ratelimit.PostbackRateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Branche la limite de débit (US7) sur le seul endpoint du postback.
 * Les autres routes (clics, tableaux de bord...) ne sont pas limitées.
 *
 * <p>{@link ObjectProvider} : les tests {@code @WebMvcTest} chargent les configurations MVC
 * mais pas les composants du module ; sans limiter, rien n'est branché au lieu d'un échec au démarrage.</p>
 */
@Configuration
@RequiredArgsConstructor
public class RateLimitWebConfig implements WebMvcConfigurer {

    private final ObjectProvider<PostbackRateLimiter> rateLimiter;
    private final ObjectProvider<AffiliateMetrics> metrics;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        rateLimiter.ifAvailable(limiter -> registry
                .addInterceptor(new PostbackRateLimitInterceptor(limiter, metrics.getObject()))
                .addPathPatterns("/api/postbacks"));
    }
}
