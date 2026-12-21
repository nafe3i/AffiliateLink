package com.affiliatelink.affiliate.ratelimit;

import com.affiliatelink.affiliate.observability.AffiliateMetrics;
import com.affiliatelink.common.exception.affiliate.RateLimitExceededException;
import com.affiliatelink.security.AccessTokenClaims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Vérifie la limite de débit AVANT le contrôleur du postback (US7).
 *
 * <p>Un intercepteur s'exécute après la chaîne Spring Security : à ce stade le token est valide
 * et le rôle ADVERTISER vérifié. Une requête sans token reste donc un 401, celle d'un publisher
 * un 403 ; seule une marque authentifiée consomme sa limite.</p>
 *
 * <p>Pas de {@code @Component} : il est créé et branché par {@code RateLimitWebConfig}.</p>
 *
 * <p>Au-delà de la limite, l'exception arrête la requête : le contrôleur n'est pas appelé,
 * la déclaration n'est pas traitée (aucune lecture ni écriture en base).</p>
 */
@RequiredArgsConstructor
public class PostbackRateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(PostbackRateLimitInterceptor.class);

    private final PostbackRateLimiter rateLimiter;
    private final AffiliateMetrics metrics;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AccessTokenClaims caller)) {
            return true;   // impossible ici : SecurityConfig exige le rôle ADVERTISER
        }

        long retryAfterSeconds = rateLimiter.tryAcquire(caller.profileId());
        if (retryAfterSeconds > 0) {
            log.warn("Postback rate limit exceeded advertiserId={} retryAfter={}s",
                    caller.profileId(), retryAfterSeconds);
            // US5 : sans tag advertiserId (cardinalité) ; QUI dépasse est dans le log ci-dessus.
            metrics.postbackLimite();
            throw new RateLimitExceededException(retryAfterSeconds);
        }
        return true;
    }
}
