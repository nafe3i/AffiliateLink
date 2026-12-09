package com.affiliatelink.profile.entity;

import com.affiliatelink.common.exception.profil.EmailRequiredException;
import com.affiliatelink.common.exception.profil.ProfileStatusConflictException;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@Table(name = "profile_profiles")
public abstract class Profile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    // Jamais le mot de passe en clair : uniquement son hash (BCrypt).
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProfileStatus status = ProfileStatus.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Profile() {
    }


    protected Profile(String email, String passwordHash) {
        if (email == null || email.isBlank()) {
            throw new EmailRequiredException("Email is required");
        }

        // Erreur de programmation (le service a oublié de hacher), pas une erreur
        // de saisie : la saisie est déjà validée par le DTO.
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash is required");
        }

        this.email = email;
        this.passwordHash = passwordHash;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public ProfileStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Rôle du profil, défini par chaque sous-classe (polymorphisme plutôt que instanceof) :
     * un nouveau type de profil ne compile pas tant qu'il ne déclare pas son rôle.
     */
    public abstract ProfileRole getRole();

    public void activate() {
        if (status != ProfileStatus.PENDING
                && status != ProfileStatus.SUSPENDED) {
            throw new ProfileStatusConflictException(
                    "Activation impossible depuis " + status
            );
        }

        status = ProfileStatus.ACTIVE;
    }

    public void suspend() {
        if (status != ProfileStatus.ACTIVE) {
            throw new ProfileStatusConflictException(
                    "Suspension impossible depuis " + status
            );
        }

        status = ProfileStatus.SUSPENDED;
    }



}
