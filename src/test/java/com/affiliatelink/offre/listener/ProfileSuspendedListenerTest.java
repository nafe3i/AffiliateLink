package com.affiliatelink.offre.listener;

import com.affiliatelink.offre.service.CampagneService;
import com.affiliatelink.profile.ProfileSuspended;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * Test unitaire du listener : il délègue la mise en pause au service
 * et ne masque jamais une erreur (Spring Modulith doit voir l'échec
 * pour pouvoir rejouer l'événement).
 */
@ExtendWith(MockitoExtension.class)
class ProfileSuspendedListenerTest {

    @Mock
    private CampagneService campagneService;

    @InjectMocks
    private ProfileSuspendedListener listener;

    @BeforeEach
    void initSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void shouldPauseCampaignsOfSuspendedAdvertiser() {
        // When
        listener.on(new ProfileSuspended(7L));

        // Then
        verify(campagneService).mettreEnPauseCampagnesAnnonceur(7L);
    }

    @Test
    void shouldRethrowFailureSoThatModulithKeepsEventIncomplete() {
        // Given
        doThrow(new IllegalStateException("db down"))
                .when(campagneService).mettreEnPauseCampagnesAnnonceur(7L);

        // When / Then
        assertThatThrownBy(() -> listener.on(new ProfileSuspended(7L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("db down");
    }
}
