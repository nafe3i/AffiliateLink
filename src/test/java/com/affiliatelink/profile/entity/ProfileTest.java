package com.affiliatelink.profile.entity;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.profil.EmailRequiredException;
import com.affiliatelink.common.exception.profil.ProfileStatusConflictException;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitaires de l'entité Profile (via Advertiser et Publisher) :
 * statut initial, email obligatoire et machine à états PENDING / ACTIVE / SUSPENDED.
 * Aucun Spring, aucune base de données.
 */
class ProfileTest {

    private static Advertiser advertiser() {
        return new Advertiser("adv@example.com", "hashed-password", "YouCode", "TECH", "https://example.com");
    }

    /** Amène un profil neuf (PENDING) dans le statut demandé en passant par des transitions légales. */
    private static void prepareStatus(Profile profile, ProfileStatus status) {
        switch (status) {
            case PENDING -> { /* statut du constructeur */ }
            case ACTIVE -> profile.activate();
            case SUSPENDED -> {
                profile.activate();
                profile.suspend();
            }
        }
    }

    @Test
    @DisplayName("Un advertiser créé a le statut PENDING")
    void newAdvertiserShouldBePending() {
        // Given / When
        Advertiser advertiser = advertiser();

        // Then
        assertThat(advertiser.getStatus()).isEqualTo(ProfileStatus.PENDING);
    }

    @Test
    @DisplayName("Un publisher créé a le statut PENDING")
    void newPublisherShouldBePending() {
        // Given / When
        Publisher publisher = new Publisher("pub@example.com", "hashed-password", "Ali", "Amine", Niche.TECH, "bio", "MA");

        // Then
        assertThat(publisher.getStatus()).isEqualTo(ProfileStatus.PENDING);
    }

    @ParameterizedTest(name = "email invalide = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldRejectProfileWithoutEmail(String email) {
        // When / Then
        assertThatThrownBy(() -> new Advertiser(email, "hashed-password", "YouCode", "TECH", "https://example.com"))
                .isInstanceOf(EmailRequiredException.class);
    }

    // --- Transitions autorisées : PENDING->ACTIVE, ACTIVE->SUSPENDED, SUSPENDED->ACTIVE

    @ParameterizedTest(name = "{0} -> {1} autorisée")
    @MethodSource("allowedTransitions")
    void shouldApplyAllowedTransition(ProfileStatus initial, ProfileStatus target) {
        // Given
        Advertiser advertiser = advertiser();
        prepareStatus(advertiser, initial);

        // When
        if (target == ProfileStatus.ACTIVE) {
            advertiser.activate();
        } else {
            advertiser.suspend();
        }

        // Then
        assertThat(advertiser.getStatus()).isEqualTo(target);
    }

    static Stream<Arguments> allowedTransitions() {
        return Stream.of(
                Arguments.of(ProfileStatus.PENDING, ProfileStatus.ACTIVE),
                Arguments.of(ProfileStatus.ACTIVE, ProfileStatus.SUSPENDED),
                Arguments.of(ProfileStatus.SUSPENDED, ProfileStatus.ACTIVE));
    }

    // --- Transitions interdites : ACTIVE->ACTIVE, PENDING->SUSPENDED, SUSPENDED->SUSPENDED

    @ParameterizedTest(name = "{0} -> {1} refusée")
    @MethodSource("forbiddenTransitions")
    void shouldRejectForbiddenTransitionAndKeepStatus(ProfileStatus initial, ProfileStatus target) {
        // Given
        Advertiser advertiser = advertiser();
        prepareStatus(advertiser, initial);

        // When / Then
        assertThatThrownBy(() -> {
            if (target == ProfileStatus.ACTIVE) {
                advertiser.activate();
            } else {
                advertiser.suspend();
            }
        }).isInstanceOf(ProfileStatusConflictException.class);
        assertThat(advertiser.getStatus())
                .as("une transition refusée ne modifie pas le statut")
                .isEqualTo(initial);
    }

    static Stream<Arguments> forbiddenTransitions() {
        return Stream.of(
                Arguments.of(ProfileStatus.ACTIVE, ProfileStatus.ACTIVE),
                Arguments.of(ProfileStatus.PENDING, ProfileStatus.SUSPENDED),
                Arguments.of(ProfileStatus.SUSPENDED, ProfileStatus.SUSPENDED));
    }

    @ParameterizedTest(name = "hash invalide = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Un profil sans hash de mot de passe est refusé (erreur de programmation)")
    void shouldRejectProfileWithoutPasswordHash(String passwordHash) {
        assertThatThrownBy(() -> new Advertiser("adv@example.com", passwordHash, "YouCode", "TECH", "https://example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void advertiserShouldRejectMissingCompanyName() {
        assertThatThrownBy(() -> new Advertiser("adv@example.com", "hashed-password", " ", "TECH", "https://example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publisherShouldRejectMissingNiche() {
        assertThatThrownBy(() -> new Publisher("pub@example.com", "hashed-password", "Ali", "Amine", null, "bio", "MA"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
