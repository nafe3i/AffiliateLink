package com.affiliatelink.security.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Propriétés JWT, liées aux clés "affiliatelink.jwt.*" de application.properties.
 *
 * <p>@Validated (brief 3, US1) : clé absente ou durée invalide = démarrage refusé.
 * La taille minimale de la clé (32 octets APRÈS décodage Base64) reste vérifiée dans
 * {@link JwtConfig} : une annotation ne sait pas décoder du Base64.</p>
 *
 * @param secret          clé HMAC encodée en Base64 (au moins 256 bits), fournie par JWT_SECRET
 * @param accessTokenTtl  durée de vie de l'access token (ex. 15m)
 * @param refreshTokenTtl durée de vie du refresh token (ex. 7d)
 */
@Validated
@ConfigurationProperties(prefix = "affiliatelink.jwt")
public record JwtProperties(

        @NotBlank String secret,

        @NotNull @DurationMin(seconds = 1) Duration accessTokenTtl,

        @NotNull @DurationMin(seconds = 1) Duration refreshTokenTtl) {
}
