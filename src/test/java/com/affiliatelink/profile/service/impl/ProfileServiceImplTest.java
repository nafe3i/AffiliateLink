package com.affiliatelink.profile.service.impl;


import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.profile.ProfileSuspended;
import com.affiliatelink.profile.dto.ProfileDTO;
import com.affiliatelink.profile.entity.Advertiser;
import com.affiliatelink.profile.entity.Publisher;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.repository.AdvertiserRepository;
import com.affiliatelink.profile.repository.ProfileRepository;
import com.affiliatelink.profile.repository.PublisherRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;
import java.util.stream.Stream;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    @Mock
    private ProfileRepository profileRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    // Dépendances de l'API publique du module (ProfileApi).
    @Mock
    private AdvertiserRepository advertiserRepository;

    @Mock
    private PublisherRepository publisherRepository;

    @InjectMocks
    private ProfileServiceImpl profileService;

    @ParameterizedTest(name = "{0} -> {1} ; événement attendu : {2}")
    @MethodSource("advertiserTransitions")
    @DisplayName("Transitions d'état d'un Advertiser et événements associés")
    void shouldApplyAdvertiserStatusTransition(
            ProfileStatus initialStatus,
            ProfileStatus expectedStatus,
            boolean eventExpected
    ) {
        // GIVEN
        Long id = 2L;
        Advertiser advertiser = new Advertiser("advertiser@example.com", "hashed-password", "YouCode", "TECH", "https://example.com"
        );
        ReflectionTestUtils.setField(advertiser, "id", id);

        switch (initialStatus) {
            case PENDING -> { /* statut par défaut */ }
            case ACTIVE -> advertiser.activate();
            case SUSPENDED -> {
                advertiser.activate();
                advertiser.suspend();
            }
        }
        Assertions.assertEquals(initialStatus, advertiser.getStatus());
        Mockito.when(profileRepository.findById(id)).thenReturn(Optional.of(advertiser));

        // Le service enregistre un TransactionSynchronization : ceci n'est PAS un vrai commit.
        TransactionSynchronizationManager.initSynchronization();
        try {
            // WHEN
            // Suspendre si la cible est SUSPENDED, sinon activer (intention explicite)
            ProfileDTO actual = expectedStatus == ProfileStatus.SUSPENDED
                    ? profileService.suspendProfile(id)
                    : profileService.activateProfile(id);

            // THEN
            Assertions.assertEquals(expectedStatus, actual.status());
            Assertions.assertEquals(expectedStatus, advertiser.getStatus());
            Assertions.assertEquals(id, actual.id());
            Assertions.assertEquals(advertiser.getEmail(), actual.email());

            if (eventExpected) {
                Mockito.verify(applicationEventPublisher).publishEvent(new ProfileSuspended(id));
            } else {
                Mockito.verifyNoInteractions(applicationEventPublisher);
            }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    static Stream<Arguments> advertiserTransitions() {
        return Stream.of(
                Arguments.of(ProfileStatus.PENDING, ProfileStatus.ACTIVE, false),
                Arguments.of(ProfileStatus.ACTIVE, ProfileStatus.SUSPENDED, true),
                Arguments.of(ProfileStatus.SUSPENDED, ProfileStatus.ACTIVE, false)
        );
    }

    @Test
    @DisplayName("La suspension d'un Publisher ne publie pas ProfileSuspended")
    void shouldSuspendActivePublisherWithoutPublishingEvent() {
        // GIVEN
        Long id = 4L;
        Publisher publisher = new Publisher("publisher@example.com", "hashed-password", "Ali", "Amine", Niche.TECH,
                "Développement informatique", "Morocco"
        );
        ReflectionTestUtils.setField(publisher, "id", id);
        publisher.activate();
        Mockito.when(profileRepository.findById(id)).thenReturn(Optional.of(publisher));

        TransactionSynchronizationManager.initSynchronization();
        try {
            // WHEN
            ProfileDTO result = profileService.suspendProfile(id);

            // THEN
            Assertions.assertEquals(ProfileStatus.SUSPENDED, result.status());
            Assertions.assertEquals(ProfileStatus.SUSPENDED, publisher.getStatus());
            Assertions.assertEquals(id, result.id());
            Assertions.assertEquals(publisher.getEmail(), result.email());
            Mockito.verifyNoInteractions(applicationEventPublisher);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Un profil absent provoque ProfileNotFoundException sans événement")
    void shouldThrowWhenProfileNotFound() {
        // GIVEN
        Long absentId = 99L;
        Mockito.when(profileRepository.findById(absentId)).thenReturn(Optional.empty());

        // WHEN / THEN
        Assertions.assertThrows(
                ProfileNotFoundException.class,
                () -> profileService.suspendProfile(absentId)
        );
        Mockito.verifyNoInteractions(applicationEventPublisher);
    }

    // =====================================
    // API PUBLIQUE : requiredActiveAdvertiser
    // (tests déplacés depuis AdvertiserServiceImplTest avec la méthode)
    // =====================================

    private static Advertiser advertiser(Long id) {
        Advertiser advertiser = new Advertiser("advertiser@example.com", "hashed-password", "YouCode", "TECH", "https://example.com");
        ReflectionTestUtils.setField(advertiser, "id", id);
        return advertiser;
    }

    @Test
    @DisplayName("L'API Profile accepte un Advertiser actif")
    void shouldAllowActiveAdvertiser() {
        Advertiser advertiser = advertiser(10L);
        advertiser.activate();
        Mockito.when(advertiserRepository.findById(10L)).thenReturn(Optional.of(advertiser));

        Assertions.assertDoesNotThrow(() -> profileService.requiredActiveAdvertiser(10L));
    }

    @ParameterizedTest(name = "statut refusé = {0}")
    @EnumSource(value = ProfileStatus.class, names = {"PENDING", "SUSPENDED"})
    void shouldRejectNonActiveAdvertiser(ProfileStatus status) {
        Advertiser advertiser = advertiser(11L);
        if (status == ProfileStatus.SUSPENDED) {
            advertiser.activate();
            advertiser.suspend();
        }
        Mockito.when(advertiserRepository.findById(11L)).thenReturn(Optional.of(advertiser));

        Assertions.assertThrows(AdvertiserNotActiveException.class,
                () -> profileService.requiredActiveAdvertiser(11L));
    }

    @Test
    void shouldRejectUnknownAdvertiserForActiveCheck() {
        Mockito.when(advertiserRepository.findById(99L)).thenReturn(Optional.empty());

        Assertions.assertThrows(ProfileNotFoundException.class,
                () -> profileService.requiredActiveAdvertiser(99L));
    }

    @ParameterizedTest(name = "identifiant invalide = {0}")
    @NullSource
    @ValueSource(longs = {0L, -1L})
    void shouldRejectInvalidAdvertiserIdForActiveCheck(Long id) {
        Assertions.assertThrows(ProfileNotFoundException.class,
                () -> profileService.requiredActiveAdvertiser(id));
        Mockito.verifyNoInteractions(advertiserRepository);
    }
}
