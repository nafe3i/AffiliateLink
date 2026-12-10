package com.affiliatelink.offre.service.impl;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.offre.OffreNotFoundException;
import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.offre.dto.CreateOffreRequest;
import com.affiliatelink.offre.dto.OffreResponse;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.Tag;
import com.affiliatelink.offre.mapper.CampagneMapper;
import com.affiliatelink.offre.mapper.OffreMapping;
import com.affiliatelink.offre.repository.CampagneRepository;
import com.affiliatelink.offre.repository.OffreRepository;
import com.affiliatelink.offre.repository.TagRepository;
import com.affiliatelink.profile.ProfileApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OffreServiceImplTest {
    @Mock
    private OffreRepository offreRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private ProfileApi profileApi;
    @Mock
    private CampagneMapper campagneMapper;
    @Mock
    private CampagneRepository campagneRepository;
    @Mock
    private OffreMapping offreMapping;
    @InjectMocks
    private OffreServiceImpl offreService;

    private static CreateOffreRequest request(List<String> tags) {
        return new CreateOffreRequest(
                "Offre Java", "Description", "https://example.com",
                Niche.TECH, tags);
    }

    @Test
    void shouldRefuseOfferWhenAdvertiserDoesNotExist() {
        CreateOffreRequest request = request(List.of("java"));
        doThrow(new ProfileNotFoundException("Advertiser not found"))
                .when(profileApi).requiredActiveAdvertiser(1L);

        assertThrows(ProfileNotFoundException.class, () -> offreService.creerOffre(1L, request));
        verifyNoInteractions(offreRepository, tagRepository, offreMapping);
    }

    @Test
    void shouldRefuseOfferWhenAdvertiserIsNotActive() {
        CreateOffreRequest request = request(List.of("java"));
        doThrow(new AdvertiserNotActiveException("Advertiser not active"))
                .when(profileApi).requiredActiveAdvertiser(1L);

        assertThrows(AdvertiserNotActiveException.class, () -> offreService.creerOffre(1L, request));
        verifyNoInteractions(offreRepository, tagRepository, offreMapping);
    }

    @Test
    void shouldNormalizeDeduplicateAndReuseOfferTags() {
        // Given : la 2e occurrence de 'java' récupère le tag déjà enregistré.
        CreateOffreRequest request = request(List.of(" JAVA ", "java", " SPRING "));
        Tag sharedJava = new Tag("java");
        when(tagRepository.findByName("java"))
                .thenReturn(Optional.empty(), Optional.of(sharedJava));
        when(tagRepository.findByName("spring")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(inv -> inv.getArgument(0));
        when(offreRepository.saveAndFlush(any(Offre.class))).thenAnswer(inv -> {
            Offre saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 9L);
            return saved;
        });
        OffreResponse expected = new OffreResponse(
                9L, 1L, "Offre Java", "Description", "https://example.com",
                Niche.TECH, null, List.of("java", "spring"));
        when(offreMapping.toResponse(any(Offre.class))).thenReturn(expected);

        TransactionSynchronizationManager.initSynchronization();
        try {
            // When
            OffreResponse result = offreService.creerOffre(1L, request);

            // Then
            assertEquals(expected, result);
            ArgumentCaptor<Offre> captor = ArgumentCaptor.forClass(Offre.class);
            verify(offreRepository).saveAndFlush(captor.capture());
            Offre saved = captor.getValue();
            assertEquals(2, saved.getTags().size());
            assertEquals(Set.of("java", "spring"),
                    saved.getTags().stream().map(Tag::getName)
                            .collect(java.util.stream.Collectors.toSet()));
            assertTrue(saved.getTags().contains(sharedJava));
            verify(tagRepository, times(2)).save(any(Tag.class));
            verify(tagRepository, times(2)).findByName("java");
            verify(tagRepository).findByName("spring");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldReuseExistingTagInsteadOfCreatingAnother() {
        CreateOffreRequest request = request(List.of(" JAVA "));
        Tag existingTag = new Tag("java");
        when(tagRepository.findByName("java")).thenReturn(Optional.of(existingTag));
        when(offreRepository.saveAndFlush(any(Offre.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        OffreResponse expected = new OffreResponse(
                null, 1L, "Offre Java", "Description", "https://example.com",
                Niche.TECH, null, List.of("java"));
        when(offreMapping.toResponse(any(Offre.class))).thenReturn(expected);

        TransactionSynchronizationManager.initSynchronization();
        try {
            offreService.creerOffre(1L, request);
            ArgumentCaptor<Offre> captor = ArgumentCaptor.forClass(Offre.class);
            verify(offreRepository).saveAndFlush(captor.capture());
            assertTrue(captor.getValue().getTags().contains(existingTag));
            verify(tagRepository, never()).save(any(Tag.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @ParameterizedTest(name = "champ de tri interdit = {0}")
    @MethodSource("invalidSortFields")
    void shouldRejectUnapprovedSortFields(String field) {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by(field));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> offreService.getAllOffres(null, null, null, null, pageable));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(offreRepository);
    }

    static Stream<String> invalidSortFields() {
        return Stream.of("niche", "advertiserId", "unexpectedProperty");
    }

    // =====================================================================
    // Tests ajoutés pour le brief 4 : recherche, consultation, modification.
    // =====================================================================

    @Test
    void getAllOffresShouldDelegateToSpecificationAndMapEachOffer() {
        // Given
        PageRequest pageable = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        Offre offre = new Offre(1L, "Offre Java", null, "https://example.com", Niche.TECH);
        when(offreRepository.findAll(
                org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<Offre>>any(),
                eq(pageable)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(offre), pageable, 1));
        OffreResponse dto = new OffreResponse(1L, 1L, "Offre Java", null, "https://example.com",
                Niche.TECH, null, List.of());
        when(offreMapping.toResponse(offre)).thenReturn(dto);

        // When
        var result = offreService.getAllOffres(Niche.TECH, 1L, "java", "java", pageable);

        // Then
        org.assertj.core.api.Assertions.assertThat(result.getContent()).containsExactly(dto);
        org.assertj.core.api.Assertions.assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getOffreShouldThrowWhenOfferDoesNotExist() {
        // Given
        when(offreRepository.findById(99L)).thenReturn(Optional.empty());

        // When / Then
        assertThrows(com.affiliatelink.common.exception.offre.OffreNotFoundException.class,
                () -> offreService.getOffre(99L));
        verifyNoInteractions(offreMapping);
    }

    @Test
    void consulterOffreAvecCampagnesShouldReturnOfferWithItsCampaigns() {
        // Given
        Offre offre = new Offre(1L, "Offre Java", null, "https://example.com", Niche.TECH);
        when(offreRepository.findById(9L)).thenReturn(Optional.of(offre));
        when(campagneRepository.findByOffre_IdOrderByIdDesc(9L)).thenReturn(List.of());
        when(campagneMapper.toResponses(List.of())).thenReturn(List.of());
        var expected = new com.affiliatelink.offre.dto.OffreDetailResponse(9L, 1L, "Offre Java", null,
                "https://example.com", Niche.TECH, null, List.of(), List.of());
        when(offreMapping.toDetailResponse(offre, List.of())).thenReturn(expected);

        // When / Then
        assertEquals(expected, offreService.consulterOffreAvecCampagnes(9L));
    }

    @Test
    void modifierOffreShouldUpdateFieldsAndReplaceTagsWithNormalizedSharedTags() {
        // Given : l'offre a le tag "java", la modification demande "SPRING" et " Docker "
        Offre offre = new Offre(1L, "Ancien titre", null, "https://old.example.com", Niche.TECH);
        offre.ajouterTag(new Tag("java"));
        when(offreRepository.findById(9L)).thenReturn(Optional.of(offre));
        Tag existingSpring = new Tag("spring");
        when(tagRepository.findByName("spring")).thenReturn(Optional.of(existingSpring));
        when(tagRepository.findByName("docker")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(inv -> inv.getArgument(0));
        var request = new com.affiliatelink.offre.dto.UpdateOffreRequest(
                "Nouveau titre", "desc", "https://new.example.com", Niche.GAMING,
                List.of("SPRING", " Docker "));

        TransactionSynchronizationManager.initSynchronization();
        try {
            // When
            offreService.modifierOffre(9L, 1L, request);

            // Then
            assertEquals("Nouveau titre", offre.getTitle());
            assertEquals(Niche.GAMING, offre.getNiche());
            assertEquals(Set.of("spring", "docker"),
                    offre.getTags().stream().map(Tag::getName)
                            .collect(java.util.stream.Collectors.toSet()));
            assertTrue(offre.getTags().contains(existingSpring), "le tag existant est réutilisé");
            verify(tagRepository, times(1)).save(any(Tag.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void modifierOffreShouldThrowWhenOfferDoesNotExist() {
        // Given
        when(offreRepository.findById(99L)).thenReturn(Optional.empty());
        var request = new com.affiliatelink.offre.dto.UpdateOffreRequest(
                "Titre", null, "https://example.com", Niche.TECH, List.of());

        // When / Then
        assertThrows(com.affiliatelink.common.exception.offre.OffreNotFoundException.class,
                () -> offreService.modifierOffre(99L, 1L, request));
        verifyNoInteractions(tagRepository);
    }

    @Test
    void modifierOffreShouldRefuseAnAdvertiserWhoDoesNotOwnTheOffer() {
        // Given : l'offre 9 appartient à l'annonceur 1, l'appelant est l'annonceur 2
        Offre offre = new Offre(1L, "Titre", null, "https://example.com", Niche.TECH);
        when(offreRepository.findById(9L)).thenReturn(Optional.of(offre));
        var request = new com.affiliatelink.offre.dto.UpdateOffreRequest(
                "Piraté", null, "https://evil.example.com", Niche.TECH, List.of());

        // When / Then : 403, et l'offre n'a pas bougé
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> offreService.modifierOffre(9L, 2L, request));
        assertEquals("Titre", offre.getTitle());
        verifyNoInteractions(tagRepository);
    }
}
