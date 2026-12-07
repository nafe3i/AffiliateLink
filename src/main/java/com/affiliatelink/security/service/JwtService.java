package com.affiliatelink.security.service;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.config.JwtProperties;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Fabrique les access tokens (JWT signés HS256, courte durée) avec JJWT.
 * Le payload d'un JWT est seulement encodé en Base64URL, PAS chiffré :
 * on n'y met donc aucune donnée personnelle (ni e-mail, ni nom).
 */
@Service
public class JwtService {

    static final String ISSUER = "affiliatelink";
    static final String ROLE_CLAIM = "role";

    private final SecretKey signingKey;
    private final Duration accessTokenTtl;

    public JwtService(SecretKey jwtSecretKey, JwtProperties properties) {
        this.signingKey = jwtSecretKey;
        this.accessTokenTtl = properties.accessTokenTtl();
    }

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

    /** Durée de vie, renvoyée au client ("expiresIn") pour qu'il sache quand rafraîchir. */
    public Duration accessTokenTtl() {
        return accessTokenTtl;
    }
}
