package com.affiliatelink.offre.service.impl;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.offre.CampagneNotFoundException;
import com.affiliatelink.common.exception.offre.CampagneNotValidateException;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.entity.enums.PayoutModel;
import com.affiliatelink.offre.mapper.CampagneMapper;
import com.affiliatelink.offre.repository.CampagneRepository;
import com.affiliatelink.offre.repository.OffreRepository;
import com.affiliatelink.profile.ProfileApi;
import com.affiliatelink.common.exception.offre.CampagneStatusConflictException;
import com.affiliatelink.common.exception.offre.OffreNotFoundException;
import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.offre.CampaignInfo;
import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.dto.CreateCampagneRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Nested;
import java.util.Set;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CampagneServiceImplTest {
    @Mock
    private CampagneRepository campagneRepository;
    @Mock
    private OffreRepository offreRepository;
    @Mock
    private ProfileApi profileApi;
    @Mock
    private CampagneMapper campagneMapper;
    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;
    @Mock
    private com.affiliatelink.offre.observability.OffreMetrics metrics;

    @InjectMocks
    private CampagneServiceImpl campagneService;

    /** Annonceur propriétaire des offres fabriquées par offre(id). */
    private static final Long OWNER = 1L;
    private static final Long OTHER_ADVERTISER = 2L;

    private static Offre offre(long id) {
        Offre offre = new Offre(1L, "Offre", "Description", "https://example.com", Niche.TECH);
        ReflectionTestUtils.setField(offre, "id", id);
        return offre;
    }

    private static Campagne campagne(Offre offre, long id) {
        Campagne c = new Campagne(offre, "Campagne " + id,
                LocalDate.of(2020, 1, 1), LocalDate.of(2100, 2, 1),
                new BigDecimal("100.00"), PayoutModel.CPC, new BigDecimal("1.00"));
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    @Test
    void shouldPausePreviousActiveCampaignWhenActivatingAnother() {
        // Given : deux campagnes de la même offre, l'une déjà ACTIVE.
        Offre offre = offre(11L);
        Campagne previous = campagne(offre, 21L);
        previous.activer(LocalDate.of(2026, 1, 2));
        Campagne next = campagne(offre, 22L);

        when(campagneRepository.findOffreIdByCampagneId(22L)).thenReturn(Optional.of(11L));
        when(offreRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(offre));
        when(campagneRepository.findById(22L)).thenReturn(Optional.of(next));
        when(campagneRepository.findByOffre_IdAndStatusAndIdNot(
                11L, CampagneStatus.ACTIVE, 22L)).thenReturn(List.of(previous));

        TransactionSynchronizationManager.initSynchronization();
        try {
            // When
            campagneService.changerStatut(22L, OWNER, CampagneStatus.ACTIVE);

            // Then
            assertEquals(CampagneStatus.PAUSED, previous.getStatus());
            assertEquals(CampagneStatus.ACTIVE, next.getStatus());
            verify(profileApi).requiredActiveAdvertiser(1L);
            verify(campagneRepository).flush();
            verify(offreRepository).findByIdForUpdate(11L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldRejectNullRequestedStatusBeforeDatabaseAccess() {
        assertThrows(CampagneNotValidateException.class,
                () -> campagneService.changerStatut(22L, OWNER, null));
        verifyNoInteractions(campagneRepository, offreRepository, profileApi);
    }

    @Test
    void shouldRejectUnknownCampaign() {
        when(campagneRepository.findOffreIdByCampagneId(99L))
                .thenReturn(Optional.empty());
        assertThrows(CampagneNotFoundException.class,
                () -> campagneService.changerStatut(99L, OWNER, CampagneStatus.ACTIVE));
        verifyNoInteractions(offreRepository, profileApi);
    }

    @Test
    void shouldPauseActiveCampaignsAfterAdvertiserSuspension() {
        // Deux offres différentes du même advertiser : chacune peut avoir
        // une campagne ACTIVE en respectant la contrainte d'unicité par offre.
        Campagne first = campagne(offre(11L), 30L);
        Campagne second = campagne(offre(12L), 31L);
        first.activer(LocalDate.of(2026, 1, 2));
        second.activer(LocalDate.of(2026, 1, 2));
        when(campagneRepository.findByOffre_AdvertiserIdAndStatus(
                1L, CampagneStatus.ACTIVE)).thenReturn(List.of(first, second));

        TransactionSynchronizationManager.initSynchronization();
        try {
            campagneService.mettreEnPauseCampagnesAnnonceur(1L);
            assertEquals(CampagneStatus.PAUSED, first.getStatus());
            assertEquals(CampagneStatus.PAUSED, second.getStatus());
            verify(campagneRepository).findByOffre_AdvertiserIdAndStatus(
                    1L, CampagneStatus.ACTIVE);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    // =====================================================================
    // Tests ajoutés pour le brief 4.
    // Le service enregistre des TransactionSynchronization (logs après commit) :
    // on active une synchronisation "factice" autour de chaque test du groupe
    // ci-dessous. Ce n'est pas un vrai commit, aucun afterCommit() n'est déclenché.
    // =====================================================================

    @Nested
    class AvecSynchronisationTransactionnelle {

        @BeforeEach
        void initSynchronization() {
            TransactionSynchronizationManager.initSynchronization();
        }

        @AfterEach
        void clearSynchronization() {
            TransactionSynchronizationManager.clearSynchronization();
        }

        private static CreateCampagneRequest request() {
            return new CreateCampagneRequest("Campagne été",
                    LocalDate.of(2030, 1, 1), LocalDate.of(2030, 2, 1),
                    new BigDecimal("500.00"), PayoutModel.CPA_PERCENT, new BigDecimal("10"));
        }

        /** Prépare les stubs communs à changerStatut() pour la campagne donnée. */
        private void givenCampaignInRepository(Offre offre, Campagne campagne) {
            when(campagneRepository.findOffreIdByCampagneId(campagne.getId()))
                    .thenReturn(Optional.of(offre.getId()));
            when(offreRepository.findByIdForUpdate(offre.getId())).thenReturn(Optional.of(offre));
            when(campagneRepository.findById(campagne.getId())).thenReturn(Optional.of(campagne));
        }

        // ---------------- createCampagne ----------------

        @Test
        void createCampagneShouldSaveDraftCampaignForActiveAdvertiser() {
            // Given
            Offre offre = offre(11L);
            when(offreRepository.findById(11L)).thenReturn(Optional.of(offre));
            when(campagneRepository.save(any(Campagne.class))).thenAnswer(inv -> {
                Campagne saved = inv.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", 40L);
                return saved;
            });
            CampagneResponse expected = new CampagneResponse(40L, 11L, "Campagne été", null, null,
                    null, PayoutModel.CPA_PERCENT, null, CampagneStatus.DRAFT);
            when(campagneMapper.toResponse(any(Campagne.class))).thenReturn(expected);

            // When
            CampagneResponse result = campagneService.createCampagne(11L, OWNER, request());

            // Then
            assertThat(result).isEqualTo(expected);
            verify(profileApi).requiredActiveAdvertiser(1L);
            var captor = org.mockito.ArgumentCaptor.forClass(Campagne.class);
            verify(campagneRepository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(CampagneStatus.DRAFT);
            assertThat(captor.getValue().getOffre()).isSameAs(offre);
        }

        @Test
        void createCampagneShouldFailWhenOfferDoesNotExist() {
            // Given
            when(offreRepository.findById(99L)).thenReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> campagneService.createCampagne(99L, OWNER, request()))
                    .isInstanceOf(OffreNotFoundException.class);
            verifyNoInteractions(profileApi);
            verify(campagneRepository, never()).save(any());
        }

        @Test
        void createCampagneShouldFailWhenAdvertiserIsNotActive() {
            // Given
            when(offreRepository.findById(11L)).thenReturn(Optional.of(offre(11L)));
            doThrow(new AdvertiserNotActiveException("Advertiser not active"))
                    .when(profileApi).requiredActiveAdvertiser(1L);

            // When / Then
            assertThatThrownBy(() -> campagneService.createCampagne(11L, OWNER, request()))
                    .isInstanceOf(AdvertiserNotActiveException.class);
            verify(campagneRepository, never()).save(any());
        }

        // ---------------- changerStatut : toutes les transitions via le service ----------------

        @ParameterizedTest(name = "service : {0} -> {1} autorisée")
        @MethodSource("com.affiliatelink.offre.service.impl.CampagneServiceImplTest#allowedServiceTransitions")
        void changerStatutShouldApplyAllowedTransition(CampagneStatus initial, CampagneStatus target) {
            // Given
            Offre offre = offre(11L);
            Campagne campagne = campagne(offre, 22L);
            ReflectionTestUtils.setField(campagne, "status", initial);
            givenCampaignInRepository(offre, campagne);

            // When
            campagneService.changerStatut(22L, OWNER, target);

            // Then
            assertThat(campagne.getStatus()).isEqualTo(target);
        }

        @ParameterizedTest(name = "service : {0} -> {1} refusée (409)")
        @MethodSource("com.affiliatelink.offre.service.impl.CampagneServiceImplTest#forbiddenServiceTransitions")
        void changerStatutShouldRejectForbiddenTransition(CampagneStatus initial, CampagneStatus target) {
            // Given
            Offre offre = offre(11L);
            Campagne campagne = campagne(offre, 22L);
            ReflectionTestUtils.setField(campagne, "status", initial);
            givenCampaignInRepository(offre, campagne);

            // When / Then
            assertThatThrownBy(() -> campagneService.changerStatut(22L, OWNER, target))
                    .isInstanceOf(CampagneStatusConflictException.class);
            assertThat(campagne.getStatus()).isEqualTo(initial);
        }

        @Test
        void changerStatutShouldRejectActivationOfExpiredCampaign() {
            // Given : campagne terminée hier
            Offre offre = offre(11L);
            Campagne campagne = new Campagne(offre, "Expirée",
                    LocalDate.now().minusDays(30), LocalDate.now().minusDays(1),
                    new BigDecimal("100"), PayoutModel.CPC, new BigDecimal("1"));
            ReflectionTestUtils.setField(campagne, "id", 22L);
            givenCampaignInRepository(offre, campagne);

            // When / Then
            assertThatThrownBy(() -> campagneService.changerStatut(22L, OWNER, CampagneStatus.ACTIVE))
                    .isInstanceOf(CampagneStatusConflictException.class)
                    .hasMessageContaining("expirée");
            assertThat(campagne.getStatus()).isEqualTo(CampagneStatus.DRAFT);
        }

        @Test
        void changerStatutShouldNotActivateWhenAdvertiserIsNotActive() {
            // Given
            Offre offre = offre(11L);
            Campagne campagne = campagne(offre, 22L);
            givenCampaignInRepository(offre, campagne);
            doThrow(new AdvertiserNotActiveException("Advertiser not active"))
                    .when(profileApi).requiredActiveAdvertiser(1L);

            // When / Then
            assertThatThrownBy(() -> campagneService.changerStatut(22L, OWNER, CampagneStatus.ACTIVE))
                    .isInstanceOf(AdvertiserNotActiveException.class);
            assertThat(campagne.getStatus()).isEqualTo(CampagneStatus.DRAFT);
            verify(campagneRepository, never()).findByOffre_IdAndStatusAndIdNot(any(), any(), any());
        }

        @Test
        void changerStatutShouldFailWhenOfferOfCampaignDisappeared() {
            // Given
            when(campagneRepository.findOffreIdByCampagneId(22L)).thenReturn(Optional.of(11L));
            when(offreRepository.findByIdForUpdate(11L)).thenReturn(Optional.empty());

            // When / Then
            assertThatThrownBy(() -> campagneService.changerStatut(22L, OWNER, CampagneStatus.PAUSED))
                    .isInstanceOf(OffreNotFoundException.class);
        }

        // ---------------- listerCampagnes ----------------

        @Test
        void listerCampagnesWithoutStatusShouldReturnAllCampaigns() {
            // Given
            PageRequest pageable = PageRequest.of(0, 10);
            Campagne campagne = campagne(offre(11L), 22L);
            when(campagneRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(campagne)));
            CampagneResponse dto = new CampagneResponse(22L, 11L, "Campagne 22", null, null, null,
                    PayoutModel.CPC, null, CampagneStatus.DRAFT);
            when(campagneMapper.toResponse(campagne)).thenReturn(dto);

            // When
            Page<CampagneResponse> result = campagneService.listerCampagnes(null, null, pageable);

            // Then
            assertThat(result.getContent()).containsExactly(dto);
            verify(campagneRepository, never()).findByStatus(any(), any());
        }

        @Test
        void listerCampagnesWithStatusShouldFilterByStatus() {
            // Given
            PageRequest pageable = PageRequest.of(0, 10);
            when(campagneRepository.findByStatus(CampagneStatus.ACTIVE, pageable))
                    .thenReturn(Page.empty(pageable));

            // When
            Page<CampagneResponse> result = campagneService.listerCampagnes(null, CampagneStatus.ACTIVE, pageable);

            // Then
            assertThat(result).isEmpty();
            verify(campagneRepository, never()).findAll(any(PageRequest.class));
        }

        // ---------------- propriété (US7) ----------------

        @Test
        void createCampagneShouldRefuseAnAdvertiserWhoDoesNotOwnTheOffer() {
            when(offreRepository.findById(11L)).thenReturn(Optional.of(offre(11L)));

            assertThatThrownBy(() -> campagneService.createCampagne(11L, OTHER_ADVERTISER, request()))
                    .isInstanceOf(AccessDeniedException.class);
            verify(campagneRepository, never()).save(any());
        }

        @Test
        void changerStatutShouldRefuseAnAdvertiserWhoDoesNotOwnTheCampaign() {
            Offre offre = offre(11L);
            Campagne campagne = campagne(offre, 22L);
            when(campagneRepository.findOffreIdByCampagneId(22L)).thenReturn(Optional.of(11L));
            when(offreRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(offre));

            assertThatThrownBy(() -> campagneService.changerStatut(22L, OTHER_ADVERTISER, CampagneStatus.ACTIVE))
                    .isInstanceOf(AccessDeniedException.class);
            assertThat(campagne.getStatus()).isEqualTo(CampagneStatus.DRAFT);
        }

        @Test
        void listerCampagnesForAnAdvertiserShouldOnlyQueryItsOwnCampaigns() {
            PageRequest pageable = PageRequest.of(0, 10);
            when(campagneRepository.findByOffre_AdvertiserId(OWNER, pageable)).thenReturn(Page.empty(pageable));
            when(campagneRepository.findByOffre_AdvertiserIdAndStatus(OWNER, CampagneStatus.ACTIVE, pageable))
                    .thenReturn(Page.empty(pageable));

            campagneService.listerCampagnes(OWNER, null, pageable);
            campagneService.listerCampagnes(OWNER, CampagneStatus.ACTIVE, pageable);

            verify(campagneRepository, never()).findAll(any(PageRequest.class));
            verify(campagneRepository, never()).findByStatus(any(), any());
        }
    }

    // ---------------- API publique OfferApi.getCampaign ----------------

    @Test
    void getCampaignShouldReturnPublicCampaignInfo() {
        // Given
        Campagne campagne = campagne(offre(11L), 22L);
        when(campagneRepository.findById(22L)).thenReturn(Optional.of(campagne));
        CampaignInfo info = new CampaignInfo(
                22L, 11L, "DRAFT", 1L, "https://example.com", "CPC", new BigDecimal("1"), new BigDecimal("1000"), "Campagne");
        when(campagneMapper.toCampaignInfo(campagne)).thenReturn(info);

        // When / Then
        assertThat(campagneService.getCampaign(22L)).isEqualTo(info);
    }

    @Test
    void getCampaignShouldFailForUnknownCampaign() {
        // Given
        when(campagneRepository.findById(99L)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> campagneService.getCampaign(99L))
                .isInstanceOf(CampagneNotFoundException.class);
    }

    /** Transitions autorisées à travers le service (PATCH /api/campaigns/{id}/status). */
    static Stream<Arguments> allowedServiceTransitions() {
        return Stream.of(
                Arguments.of(CampagneStatus.DRAFT, CampagneStatus.ACTIVE),
                Arguments.of(CampagneStatus.ACTIVE, CampagneStatus.PAUSED),
                Arguments.of(CampagneStatus.PAUSED, CampagneStatus.ACTIVE),
                Arguments.of(CampagneStatus.ACTIVE, CampagneStatus.ENDED),
                Arguments.of(CampagneStatus.PAUSED, CampagneStatus.ENDED));
    }

    /**
     * Toutes les autres combinaisons (16 - 5 = 11) sont interdites,
     * y compris tout retour vers DRAFT, refusé par le service lui-même.
     */
    static Stream<Arguments> forbiddenServiceTransitions() {
        Set<String> allowed = Set.of("DRAFT>ACTIVE", "ACTIVE>PAUSED", "PAUSED>ACTIVE",
                "ACTIVE>ENDED", "PAUSED>ENDED");
        return Stream.of(CampagneStatus.values())
                .flatMap(from -> Stream.of(CampagneStatus.values())
                        .filter(to -> !allowed.contains(from + ">" + to))
                        .map(to -> Arguments.of(from, to)));
    }
}
