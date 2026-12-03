package com.affiliatelink.profile;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.profile.entity.Advertiser;
import com.affiliatelink.profile.entity.Publisher;
import com.affiliatelink.profile.repository.AdvertiserRepository;
import com.affiliatelink.profile.repository.PublisherRepository;
import com.affiliatelink.profile.service.ProfileService;
import com.affiliatelink.support.DatabaseCleaner;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.AssertablePublishedEvents;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test du module profile seul (@ApplicationModuleTest) : seuls les beans du package
 * com.affiliatelink.profile sont démarrés, le module offre n'est pas chargé.
 *
 * On vérifie l'événement publié vers les autres modules :
 * la suspension d'un advertiser publie ProfileSuspended, son activation n'en publie aucun.
 */
@ApplicationModuleTest
@ActiveProfiles("test")
class ProfileModuleIT implements PostgresContainer {

    @Autowired
    private ProfileService profileService;
    @Autowired
    private AdvertiserRepository advertiserRepository;
    @Autowired
    private PublisherRepository publisherRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.clean(jdbcTemplate);
    }

    private Long givenAdvertiser(boolean active) {
        Advertiser advertiser = new Advertiser("adv@example.com", "hashed-password", "YouCode", "TECH", "https://example.com");
        if (active) {
            advertiser.activate();
        }
        return advertiserRepository.save(advertiser).getId();
    }

    @Test
    @DisplayName("Suspendre un advertiser actif publie ProfileSuspended avec son id")
    void suspendingAdvertiserShouldPublishProfileSuspended(AssertablePublishedEvents events) {
        // Given
        Long advertiserId = givenAdvertiser(true);

        // When
        transactionTemplate.executeWithoutResult(tx -> profileService.changeProfileStatus(advertiserId));

        // Then
        assertThat(events)
                .contains(ProfileSuspended.class)
                .matching(ProfileSuspended::profileId, advertiserId);
    }

    @Test
    @DisplayName("Activer un advertiser ne publie aucun ProfileSuspended")
    void activatingAdvertiserShouldNotPublishAnyEvent(AssertablePublishedEvents events) {
        // Given
        Long advertiserId = givenAdvertiser(false);

        // When
        transactionTemplate.executeWithoutResult(tx -> profileService.changeProfileStatus(advertiserId));

        // Then
        assertThat(events.ofType(ProfileSuspended.class)).isEmpty();
    }

    @Test
    @DisplayName("Suspendre un publisher ne publie pas ProfileSuspended (il n'a pas de campagnes)")
    void suspendingPublisherShouldNotPublishEvent(AssertablePublishedEvents events) {
        // Given
        Publisher publisher = new Publisher("pub@example.com", "hashed-password", "Ali", "Amine", Niche.TECH, "bio", "MA");
        publisher.activate();
        Long publisherId = publisherRepository.save(publisher).getId();

        // When
        transactionTemplate.executeWithoutResult(tx -> profileService.changeProfileStatus(publisherId));

        // Then
        assertThat(events.ofType(ProfileSuspended.class)).isEmpty();
    }
}
