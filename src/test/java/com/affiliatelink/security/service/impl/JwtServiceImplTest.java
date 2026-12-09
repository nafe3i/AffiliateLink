package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import com.affiliatelink.security.config.JwtProperties;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Génération et validation des access tokens, sans Spring : JwtService est un simple objet Java.
 * Chaque test d'échec correspond à une attaque ou à un token inutilisable.
 */
class JwtServiceImplTest {

    private static final Duration TTL = Duration.ofMinutes(15);

    private final SecretKey key = key((byte) 1);
    private final JwtService jwtService =
            new JwtServiceImpl(key, new JwtProperties("unused-here", TTL, Duration.ofDays(7)));

    /** Clé de test de 32 octets (256 bits), différente selon la graine. */
    private static SecretKey key(byte seed) {
        byte[] bytes = new byte[32];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (seed + i);
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Token signé avec la bonne clé, mais dont on choisit le contenu (pour les cas limites). */
    private String signedToken(String issuer, String subject, Object role, Instant expiration) {
        var builder = Jwts.builder().issuer(issuer).subject(subject).claim(JwtService.ROLE_CLAIM, role);
        if (expiration != null) {
            builder.expiration(Date.from(expiration));
        }
        return builder.signWith(key, Jwts.SIG.HS256).compact();
    }

    private static Instant inFiveMinutes() {
        return Instant.now().plus(Duration.ofMinutes(5));
    }

    // ------------------------------------------------------------------ génération

    @Test
    void generatedTokenShouldContainIdRoleIssuerAndShortExpiration() {
        Instant before = Instant.now();

        String token = jwtService.generateAccessToken(3L, ProfileRole.ADVERTISER);

        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        assertThat(claims.getIssuer()).isEqualTo("affiliatelink");
        assertThat(claims.getSubject()).isEqualTo("3");
        assertThat(claims.get("role", String.class)).isEqualTo("ADVERTISER");
        // exp = iat + 15 min (précision à la seconde : NumericDate)
        assertThat(claims.getExpiration().toInstant().getEpochSecond() - claims.getIssuedAt().toInstant().getEpochSecond())
                .isEqualTo(TTL.toSeconds());
        assertThat(claims.getIssuedAt().toInstant()).isAfterOrEqualTo(before.minusSeconds(1));
    }

    @Test
    void generatedTokenShouldNotContainPersonalData() {
        String token = jwtService.generateAccessToken(3L, ProfileRole.PUBLISHER);

        String payloadJson = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);

        assertThat(payloadJson).doesNotContain("@").doesNotContain("email");
    }

    // ------------------------------------------------------------------ validation : cas positif

    @Test
    void parseShouldReturnIdentityOfAValidToken() {
        String token = jwtService.generateAccessToken(42L, ProfileRole.ADMIN);

        AccessTokenClaims claims = jwtService.parseAccessToken(token);

        assertThat(claims).isEqualTo(new AccessTokenClaims(42L, ProfileRole.ADMIN));
    }

    // ------------------------------------------------------------------ validation : refus

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void parseShouldRejectMissingToken(String token) {
        assertThatThrownBy(() -> jwtService.parseAccessToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void parseShouldRejectMalformedToken() {
        assertThatThrownBy(() -> jwtService.parseAccessToken("abc.def"))
                .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void parseShouldRejectExpiredToken() {
        String expired = signedToken("affiliatelink", "3", "ADVERTISER", Instant.now().minusSeconds(60));

        assertThatThrownBy(() -> jwtService.parseAccessToken(expired))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void parseShouldRejectTamperedPayload() {
        String token = jwtService.generateAccessToken(3L, ProfileRole.ADVERTISER);
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("ADVERTISER", "ADMIN");
        String tampered = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void parseShouldRejectTokenSignedWithAnotherKey() {
        String foreign = Jwts.builder().issuer("affiliatelink").subject("3").claim("role", "ADMIN")
                .expiration(Date.from(inFiveMinutes()))
                .signWith(key((byte) 99), Jwts.SIG.HS256).compact();

        assertThatThrownBy(() -> jwtService.parseAccessToken(foreign))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void parseShouldRejectUnsignedToken() {
        // alg "none" : un token qui prétend ne pas avoir besoin de signature
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"iss\":\"affiliatelink\",\"sub\":\"1\",\"role\":\"ADMIN\"}".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> jwtService.parseAccessToken(header + "." + payload + "."))
                .isInstanceOf(UnsupportedJwtException.class);
    }

    @Test
    void parseShouldRejectForeignIssuer() {
        String token = signedToken("pirate", "3", "ADVERTISER", inFiveMinutes());

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(IncorrectClaimException.class);
    }

    @Test
    void parseShouldRejectTokenWithoutExpiration() {
        // JJWT accepte un token sans exp : c'est JwtService qui l'exige (sinon valable à vie).
        String token = signedToken("affiliatelink", "3", "ADVERTISER", null);

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(JwtException.class)
                .hasMessage("Missing expiration");
    }

    @Test
    void parseShouldRejectNonNumericSubject() {
        String token = signedToken("affiliatelink", "abc", "ADVERTISER", inFiveMinutes());

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(JwtException.class)
                .hasMessage("Invalid subject");
    }

    @Test
    void parseShouldRejectMissingRole() {
        String token = signedToken("affiliatelink", "3", null, inFiveMinutes());

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(JwtException.class)
                .hasMessage("Missing role");
    }

    @Test
    void parseShouldRejectUnknownRole() {
        String token = signedToken("affiliatelink", "3", "SUPERADMIN", inFiveMinutes());

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(JwtException.class)
                .hasMessage("Invalid role");
    }
}
