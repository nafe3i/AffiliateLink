package com.affiliatelink.security.entity;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Refresh token stocké côté serveur (état) : c'est ce qui le rend révocable,
 * contrairement à l'access token JWT, vérifié sans base (stateless).
 */
@Entity
@Table(name = "security_refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false)
    private Long profileId;

    // Empreinte SHA-256 en hexadécimal, jamais la valeur envoyée au client.
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    // null = encore valide ; une date = révoqué à ce moment (garde une trace, utile en US4).
    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RefreshToken() {
    }

    public RefreshToken(Long profileId, String tokenHash, Instant createdAt, Instant expiresAt) {
        this.profileId = profileId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    /** Utilisable seulement s'il n'est ni révoqué ni expiré. */
    public boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public Long getId() {
        return id;
    }

    public Long getProfileId() {
        return profileId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }
}
