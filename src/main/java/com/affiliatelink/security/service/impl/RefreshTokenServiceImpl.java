package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.RefreshTokenService;
import com.affiliatelink.common.exception.security.InvalidRefreshTokenException;
import com.affiliatelink.security.config.JwtProperties;
import com.affiliatelink.security.entity.RefreshToken;
import com.affiliatelink.security.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Cycle de vie des refresh tokens : émission, rotation, révocation.
 *
 * <p>Valeur opaque aléatoire, renvoyée UNE fois au client, stockée uniquement sous forme
 * d'empreinte SHA-256. Chaque token ne sert qu'une fois (rotation) : le présenter une
 * seconde fois révoque toute sa famille (détection de vol).</p>
 */
@Service
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenServiceImpl.class);
    private static final int TOKEN_BYTES = 32; // 256 bits d'aléa

    // CSPRNG : générateur aléatoire cryptographique (imprévisible), contrairement à java.util.Random.
    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;
    private final Clock clock;

    @Autowired // deux constructeurs : on indique à Spring lequel utiliser
    public RefreshTokenServiceImpl(RefreshTokenRepository refreshTokenRepository, JwtProperties properties) {
        this(refreshTokenRepository, properties, Clock.systemUTC());
    }

    /** Horloge injectable : les tests contrôlent "maintenant" (expiration) sans attendre 7 jours. */
    RefreshTokenServiceImpl(RefreshTokenRepository refreshTokenRepository, JwtProperties properties, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTtl = properties.refreshTokenTtl();
        this.clock = clock;
    }

    /**
     * Ouvre une nouvelle session (nouvelle famille) : appelé au login.
     *
     * @return la valeur en clair, à envoyer au client ; elle n'est conservée nulle part côté serveur
     */
    @Override
    @Transactional
    public String issue(Long profileId) {
        return issue(profileId, UUID.randomUUID());
    }

    /** Émet le token suivant d'une session existante (rotation). */
    @Override
    @Transactional
    public String issue(Long profileId, UUID familyId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        // Base64URL sans "=" : sûr dans un JSON, un en-tête ou une URL.
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = clock.instant();
        refreshTokenRepository.save(
                new RefreshToken(profileId, hash(rawToken), familyId, now, now.plus(refreshTokenTtl)));
        return rawToken;
    }

    /**
     * Consomme un refresh token : le valide puis le révoque (il ne pourra plus servir).
     *
     * <p>{@code noRollbackFor} : en cas de réutilisation, la révocation de la famille doit
     * être ENREGISTRÉE même si on lève ensuite une exception (sinon le rollback l'annulerait).</p>
     *
     * @return le profil et la famille, pour émettre le token suivant de la même session
     * @throws InvalidRefreshTokenException token absent, inconnu, expiré, révoqué ou déjà utilisé
     */
    @Override
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public ConsumedRefreshToken consume(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        RefreshToken token = refreshTokenRepository.findForUpdateByTokenHash(hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        Instant now = clock.instant();

        if (token.isRevoked()) {
            // Un token déjà consommé revient : soit le client légitime, soit un voleur l'a utilisé
            // avant lui. Impossible de savoir lequel : on coupe toute la session (OAuth 2.0
            // Security BCP, refresh token rotation).
            int revoked = refreshTokenRepository.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token reuse detected profileId={} revokedTokens={}", token.getProfileId(), revoked);
            throw new InvalidRefreshTokenException();
        }
        if (!token.isActive(now)) {
            throw new InvalidRefreshTokenException(); // expiré
        }

        token.revoke(now); // rotation : usage unique (UPDATE au commit)
        return new ConsumedRefreshToken(token.getProfileId(), token.getFamilyId());
    }

    /**
     * Déconnexion : révoque toute la session à laquelle appartient ce token.
     * Silencieux si le token est inconnu : la réponse ne doit rien révéler, et se déconnecter
     * deux fois n'est pas une erreur (opération idempotente).
     */
    @Override
    @Transactional
    public void revokeSessionOf(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    /** Révoque toute une session (compte devenu inactif). */
    @Override
    @Transactional
    public void revokeFamily(UUID familyId) {
        refreshTokenRepository.revokeFamily(familyId, clock.instant());
    }

    @Override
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
