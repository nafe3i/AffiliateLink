package com.affiliatelink.security.service;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;

import java.time.Duration;

/**
 * Émission et vérification des access tokens JWT.
 *
 * <p>Implémentation : {@link com.affiliatelink.security.service.impl.JwtServiceImpl} (JJWT, HS256).</p>
 */
public interface JwtService {

    /** Émetteur (claim "iss") exigé à la vérification. */
    String ISSUER = "affiliatelink";

    /** Nom du claim privé qui porte le rôle (ADVERTISER, PUBLISHER, ADMIN). */
    String ROLE_CLAIM = "role";

    /** Signe un access token de courte durée pour ce profil et ce rôle. */
    String generateAccessToken(Long profileId, ProfileRole role);

    /**
     * Vérifie signature, expiration et émetteur, puis extrait l'identité.
     *
     * @throws com.affiliatelink.common.exception.security.InvalidAccessTokenException token invalide ou expiré
     */
    AccessTokenClaims parseAccessToken(String token);

    /** Durée de vie, renvoyée au client ("expiresIn") pour qu'il sache quand rafraîchir. */
    Duration accessTokenTtl();
}
