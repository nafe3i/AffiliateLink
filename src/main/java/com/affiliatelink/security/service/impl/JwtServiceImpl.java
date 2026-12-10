package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import com.affiliatelink.security.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Fabrique et vérifie les access tokens (JWT signés HS256, courte durée) avec JJWT.
 * Le payload d'un JWT est seulement encodé en Base64URL, PAS chiffré :
 * on n'y met donc aucune donnée personnelle (ni e-mail, ni nom).
 */
@Service
public class JwtServiceImpl implements JwtService {

    // ISSUER et ROLE_CLAIM : constantes de l'interface JwtService (contrat du token).

    private final SecretKey signingKey;
    private final Duration accessTokenTtl;
    private final JwtParser parser;

    public JwtServiceImpl(SecretKey jwtSecretKey, JwtProperties properties) {
        this.signingKey = jwtSecretKey;
        this.accessTokenTtl = properties.accessTokenTtl();
        // Construit UNE fois au démarrage : immuable et thread-safe, partagé par toutes les requêtes.
        this.parser = Jwts.parser()
                .verifyWith(jwtSecretKey)   // la clé fixe aussi l'algorithme accepté (HMAC-SHA256)
                .requireIssuer(ISSUER)      // iss obligatoire et égal à "affiliatelink"
                .build();
    }

    @Override
    public String generateAccessToken(Long profileId, ProfileRole role) {
        Instant now = Instant.now();

        return Jwts.builder()
                .issuer(ISSUER)                                  // iss : qui a émis le token
                .subject(String.valueOf(profileId))              // sub : à qui il appartient (id, pas l'e-mail)
                .issuedAt(Date.from(now))                        // iat : émis à
                .expiration(Date.from(now.plus(accessTokenTtl))) // exp : expire à (now + 15 min)
                .claim(ROLE_CLAIM, role.name())                  // claim privé : ADVERTISER / PUBLISHER / ADMIN
                .signWith(signingKey, Jwts.SIG.HS256)            // alg imposé : HS256, jamais déduit de la clé
                .compact();                                      // header.payload.signature en Base64URL
    }

    /**
     * Vérifie un access token et en extrait l'identité.
     *
     * @throws JwtException si le token est absent, mal formé, falsifié, expiré,
     *                      sans expiration, ou si ses claims sont inutilisables
     */
    @Override
    public AccessTokenClaims parseAccessToken(String token) {
        // ① Le token existe
        if (token == null || token.isBlank()) {
            throw new JwtException("Missing token");
        }

        // ② JJWT vérifie : forme, algorithme, signature, iss, exp s'il est présent
        Claims claims = parser.parseSignedClaims(token).getPayload();

        // ③ exp est optionnel pour la RFC 7519 : on l'exige (sinon token valable à vie)
        if (claims.getExpiration() == null) {
            throw new JwtException("Missing expiration");
        }

        // ④ sub -> Long
        Long profileId;
        try {
            profileId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException ex) {
            throw new JwtException("Invalid subject");
        }

        // ⑤ role -> ProfileRole
        String roleName = claims.get(ROLE_CLAIM, String.class);
        if (roleName == null) {
            throw new JwtException("Missing role");
        }
        ProfileRole role;
        try {
            role = ProfileRole.valueOf(roleName);
        } catch (IllegalArgumentException ex) {
            throw new JwtException("Invalid role");
        }

        return new AccessTokenClaims(profileId, role);
    }

    /**
     * Durée de vie, renvoyée au client ("expiresIn") pour qu'il sache quand rafraîchir.
     */
    @Override
    public Duration accessTokenTtl() {
        return accessTokenTtl;
    }
}