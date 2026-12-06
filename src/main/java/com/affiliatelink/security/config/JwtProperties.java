package com.affiliatelink.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Propriétés JWT, liées aux clés "affiliatelink.jwt.*" de application.properties.
 *
 * @param secret         clé HMAC encodée en Base64 (au moins 256 bits), fournie par JWT_SECRET
 * @param accessTokenTtl  durée de vie de l'access token (ex. 15m)
 * @param refreshTokenTtl durée de vie du refresh token (ex. 7d)
 */
@ConfigurationProperties(prefix = "affiliatelink.jwt")
public record JwtProperties(String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {
}
