package com.affiliatelink.profile.repository;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.profile.entity.Advertiser;
import com.affiliatelink.profile.entity.Profile;
import com.affiliatelink.profile.entity.Publisher;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.support.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Persistance des profils (héritage JOINED) et unicité de l'email,
 * sur une vraie base PostgreSQL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ProfileRepositoryIT extends AbstractPostgresIT {

    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private AdvertiserRepository advertiserRepository;
    @Autowired
    private PublisherRepository publisherRepository;

    @Test
    void existsByEmailShouldFindAdvertisersAndPublishers() {
        // Given
        advertiserRepository.saveAndFlush(
                new Advertiser("adv@example.com", "hashed-password", "YouCode", "TECH", "https://example.com"));
        publisherRepository.saveAndFlush(
                new Publisher("pub@example.com", "hashed-password", "Ali", "Amine", Niche.TECH, "bio", "MA"));

        // When / Then
        assertThat(profileRepository.existsByEmail("adv@example.com")).isTrue();
        assertThat(profileRepository.existsByEmail("pub@example.com")).isTrue();
        assertThat(profileRepository.existsByEmail("other@example.com")).isFalse();
    }

    @Test
    void savedProfileShouldBePendingWithCreationDate() {
        // When
        Advertiser saved = advertiserRepository.saveAndFlush(
                new Advertiser("adv@example.com", "hashed-password", "YouCode", "TECH", "https://example.com"));

        // Then
        Profile reloaded = profileRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded).isInstanceOf(Advertiser.class);
        assertThat(reloaded.getStatus()).isEqualTo(ProfileStatus.PENDING);
        assertThat(reloaded.getCreatedAt()).isNotNull();
    }

    @Test
    void databaseShouldRejectSameEmailForAdvertiserAndPublisher() {
        // Given
        advertiserRepository.saveAndFlush(
                new Advertiser("same@example.com", "hashed-password", "YouCode", "TECH", "https://example.com"));

        // When / Then
        assertThatThrownBy(() -> publisherRepository.saveAndFlush(
                new Publisher("same@example.com", "hashed-password", "Ali", "Amine", Niche.TECH, "bio", "MA")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
