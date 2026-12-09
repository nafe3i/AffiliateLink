package com.affiliatelink.offre.controller;

import com.affiliatelink.security.config.SecurityConfig;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.WithAccessToken;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.offre.OffreNotFoundException;
import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.offre.dto.CreateOffreRequest;
import com.affiliatelink.offre.dto.OffreResponse;
import com.affiliatelink.offre.service.OffreService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.affiliatelink.offre.dto.UpdateOffreRequest;
import org.springframework.security.access.AccessDeniedException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Couche web de OffreController : création (201 + Location), validation (400),
 * advertiser inexistant (404) ou non actif (409), et transmission des critères
 * de recherche / pagination / tri au service.
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(OffreController.class)
@WithAccessToken(role = ProfileRole.ADVERTISER) // identité par défaut des requêtes de cette classe
class OffreControllerIT {

    private static final String VALID_BODY = """
            {"title":"Offre Java","description":"desc",
             "landingUrl":"https://example.com","niche":"TECH","tags":["Java","Spring"]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // requis par SecurityConfig (filtre JWT) ; jamais appelé : aucune requête n'a d'en-tête Bearer
    private JwtService jwtService;

    @MockitoBean
    private OffreService offreService;

    private static OffreResponse response() {
        return new OffreResponse(10L, 1L, "Offre Java", "desc", "https://example.com",
                Niche.TECH, Instant.parse("2026-01-01T00:00:00Z"), List.of("java", "spring"));
    }

    @Test
    void createShouldReturn201WithLocationAndLowercaseTags() throws Exception {
        // Given
        when(offreService.creerOffre(eq(1L), any(CreateOffreRequest.class))).thenReturn(response());

        // When / Then
        mockMvc.perform(post("/api/offres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/offres/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.tags[0]").value("java"));
    }

    @Test
    void createShouldReturn400WhenMoreThanFiveTags() throws Exception {
        // Given
        String body = VALID_BODY.replace("[\"Java\",\"Spring\"]", "[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\"]");

        // When / Then
        mockMvc.perform(post("/api/offres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.tags").exists());
        verify(offreService, never()).creerOffre(any(), any());
    }

    @Test
    void createShouldReturn404WhenAdvertiserDoesNotExist() throws Exception {
        // Given
        when(offreService.creerOffre(eq(1L), any(CreateOffreRequest.class)))
                .thenThrow(new ProfileNotFoundException("Advertiser not found : 1"));

        // When / Then
        mockMvc.perform(post("/api/offres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Advertiser not found : 1"))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }

    @Test
    void createShouldReturn409WhenAdvertiserIsNotActive() throws Exception {
        // Given
        when(offreService.creerOffre(eq(1L), any(CreateOffreRequest.class)))
                .thenThrow(new AdvertiserNotActiveException("Advertiser not active"));

        // When / Then
        mockMvc.perform(post("/api/offres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("Advertiser not active"))
                .andExpect(jsonPath("$.error").value("ADVERTISER_NOT_ACTIVE"));
    }

    @Test
    void getShouldReturn404WhenOfferDoesNotExist() throws Exception {
        // Given
        when(offreService.consulterOffreAvecCampagnes(99L))
                .thenThrow(new OffreNotFoundException("Offre introuvable : 99"));

        // When / Then
        mockMvc.perform(get("/api/offres/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("OFFRE_NOT_FOUND"));
    }

    @Test
    void searchShouldPassCriteriaPaginationAndSortToService() throws Exception {
        // Given
        when(offreService.getAllOffres(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response())));

        // When
        mockMvc.perform(get("/api/offres")
                        .param("niche", "TECH")
                        .param("advertiserId", "1")
                        .param("tag", "java")
                        .param("keyword", "offre")
                        .param("page", "2")
                        .param("size", "5")
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10));

        // Then
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(offreService).getAllOffres(eq(Niche.TECH), eq(1L), eq("java"), eq("offre"),
                pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort().getOrderFor("title").getDirection())
                .isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void searchWithoutCriteriaShouldUseDefaultPageAndSortByCreatedAtDesc() throws Exception {
        // Given
        when(offreService.getAllOffres(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // When
        mockMvc.perform(get("/api/offres")).andExpect(status().isOk());

        // Then
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(offreService).getAllOffres(isNull(), isNull(), isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void searchShouldReturn400WhenSortFieldIsNotAllowed() throws Exception {
        // Given
        when(offreService.getAllOffres(any(), any(), any(), any(), any(Pageable.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Champ de tri non autorisé : niche"));

        // When / Then
        mockMvc.perform(get("/api/offres").param("sort", "niche"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Champ de tri non autorisé : niche"));
    }

    @Test
    void searchShouldReturn400WhenNicheIsUnknown() throws Exception {
        mockMvc.perform(get("/api/offres").param("niche", "COOKING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PARAMETER"));
    }

    @Test
    void createShouldTakeTheAdvertiserFromTheTokenNotFromTheBody() throws Exception {
        // Given : un client malveillant glisse l'id d'un autre annonceur dans le corps
        when(offreService.creerOffre(eq(1L), any(CreateOffreRequest.class))).thenReturn(response());
        String forged = VALID_BODY.replace("{\"title\"", "{\"advertiserId\":999,\"title\"");

        // When / Then : le champ est ignoré, l'offre est créée pour l'appelant (id 1 du token)
        mockMvc.perform(post("/api/offres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(forged))
                .andExpect(status().isCreated());
        verify(offreService).creerOffre(eq(1L), any(CreateOffreRequest.class));
        verify(offreService, never()).creerOffre(eq(999L), any());
    }

    @Test
    void updateShouldReturn403WhenCallerDoesNotOwnTheOffer() throws Exception {
        // Given
        when(offreService.modifierOffre(eq(10L), eq(1L), any(UpdateOffreRequest.class)))
                .thenThrow(new AccessDeniedException("Not the owner of this offer"));

        // When / Then
        mockMvc.perform(put("/api/offres/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Titre","landingUrl":"https://example.com","niche":"TECH","tags":[]}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }
}
