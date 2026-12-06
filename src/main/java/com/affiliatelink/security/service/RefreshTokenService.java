package com.affiliatelink.security.service;

import com.affiliatelink.security.config.JwtProperties;
import com.affiliatelink.security.entity.RefreshToken;
import com.affiliatelink.security.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Émet les refresh tokens : valeur opaque aléatoire, renvoyée UNE fois au client,
 * stockée uniquement sous forme d'empreinte SHA-256.
 */
@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32; // 256 bits d'aléa

    // CSPRNG : générateur aléatoire cryptographique (imprévisible), contrairement à java.util.Random.
    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties properties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTtl = properties.refreshTokenTtl();
    }

    /**
     * Crée et stocke un refresh token pour ce profil.
     *
     * @return la valeur en clair, à envoyer au client ; elle n'est conservée nulle part côté serveur
     */
    @Transactional
    public String issue(Long profileId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        // Base64URL sans "=" : sûr dans un JSON, un en-tête ou une URL.
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = Instant.now();
        refreshTokenRepository.save(
                new RefreshToken(profileId, hash(rawToken), now, now.plus(refreshTokenTtl)));
        return rawToken;
    }

    public Duration refreshTokenTtl() {
        return refreshTokenTtl;
    }

    /**
     * SHA-256 et non BCrypt : le token a déjà 256 bits d'aléa, impossible à deviner par force brute ;
     * un hash rapide et déterministe suffit et permet de le RETROUVER par son empreinte (findByTokenHash).
     * BCrypt est lent et salé aléatoirement : même entrée -> hash différent, donc aucune recherche possible.
     */
    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 est garanti présent dans toute JVM (spécification Java SE).
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
