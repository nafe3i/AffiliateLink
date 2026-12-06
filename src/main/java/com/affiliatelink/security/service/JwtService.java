package com.affiliatelink.security.service;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.config.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Fabrique les access tokens (JWT signés HS256, courte durée).
 * Le payload d'un JWT est seulement encodé en Base64URL, PAS chiffré :
 * on n'y met donc aucune donnée personnelle (ni e-mail, ni nom).
 */
@Service
public class JwtService {

    static final String ISSUER = "affiliatelink";
    static final String ROLE_CLAIM = "role";

    private final JwtEncoder jwtEncoder;
    private final Duration accessTokenTtl;

    public JwtService(JwtEncoder jwtEncoder, JwtProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.accessTokenTtl = properties.accessTokenTtl();
    }

    public String generateAccessToken(Long profileId, ProfileRole role) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)                          // iss : qui a émis le token
                .subject(String.valueOf(profileId))      // sub : à qui il appartient (id, pas l'e-mail)
                .issuedAt(now)                           // iat : émis à
                .expiresAt(now.plus(accessTokenTtl))     // exp : expire à (now + 15 min)
                .claim(ROLE_CLAIM, role.name())          // claim privé : ADVERTISER / PUBLISHER / ADMIN
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build(); // alg : HS256

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Durée de vie, renvoyée au client ("expiresIn") pour qu'il sache quand rafraîchir. */
    public Duration accessTokenTtl() {
        return accessTokenTtl;
    }
}
