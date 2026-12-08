package com.affiliatelink.offre.controller;

import com.affiliatelink.security.config.SecurityConfig;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.WithAccessToken;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.exception.offre.CampagneNotFoundException;
import com.affiliatelink.common.exception.offre.CampagneNotValidateException;
import com.affiliatelink.common.exception.offre.CampagneStatusConflictException;
import com.affiliatelink.common.exception.offre.OffreNotFoundException;
import com.affiliatelink.offre.dto.CampagneResponse;
import com.affiliatelink.offre.dto.CreateCampagneRequest;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.entity.enums.PayoutModel;
import com.affiliatelink.offre.service.CampagneService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import static org.mockito.ArgumentMatchers.isNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Couche web de CampagneController : création (201), règles de rémunération (400),
 * offre ou campagne inexistante (404), transition interdite ou campagne expirée (409).
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(CampagneController.class)
@WithAccessToken(role = ProfileRole.ADVERTISER) // identité par défaut des requêtes de cette classe
class CampagneControllerIT {

    private static final String VALID_BODY = """
            {"name":"Campagne été","startDate":"2030-01-01","endDate":"2030-02-01",
             "budget":500.00,"payoutModel":"CPC","payoutValue":1.50}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // requis par SecurityConfig (filtre JWT) ; jamais appelé : aucune requête n'a d'en-tête Bearer
    private JwtService jwtService;

    @MockitoBean
    private CampagneService campagneService;

    @Test
    void createShouldReturn201WithDraftCampaign() throws Exception {
        // Given
        when(campagneService.createCampagne(eq(10L), eq(1L), any(CreateCampagneRequest.class)))
                .thenReturn(new CampagneResponse(20L, 10L, "Campagne été",
                        LocalDate.of(2030, 1, 1), LocalDate.of(2030, 2, 1),
                        new BigDecimal("500.00"), PayoutModel.CPC, new BigDecimal("1.50"),
                        CampagneStatus.DRAFT));

        // When / Then
        mockMvc.perform(post("/api/offres/10/campaigns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.offreId").value(10))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void createShouldReturn400WhenPayoutIsNotPositive() throws Exception {
        // Given : payoutValue = 0 -> refusé par @Positive avant même le service
        String body = VALID_BODY.replace("\"payoutValue\":1.50", "\"payoutValue\":0");

        // When / Then
        mockMvc.perform(post("/api/offres/10/campaigns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.payoutValue").exists());
        verify(campagneService, never()).createCampagne(any(), any(), any());
    }

    @Test
    void createShouldReturn400WhenDomainRuleIsBroken() throws Exception {
        // Given : règle métier de l'entité (ex. date de fin avant la date de début)
        when(campagneService.createCampagne(eq(10L), eq(1L), any(CreateCampagneRequest.class)))
                .thenThrow(new CampagneNotValidateException(
                        "La date de fin doit être après la date de début"));

        // When / Then
        mockMvc.perform(post("/api/offres/10/campaigns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La date de fin doit être après la date de début"))
                .andExpect(jsonPath("$.error").value("CAMPAGNE_INVALID"));
    }

    @Test
    void createShouldReturn404WhenOfferDoesNotExist() throws Exception {
        // Given
        when(campagneService.createCampagne(eq(99L), eq(1L), any(CreateCampagneRequest.class)))
                .thenThrow(new OffreNotFoundException("Offre introuvable : 99"));

        // When / Then
        mockMvc.perform(post("/api/offres/99/campaigns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("OFFRE_NOT_FOUND"));
    }

    @Test
    void changeStatusShouldReturn204WhenTransitionIsAllowed() throws Exception {
        mockMvc.perform(patch("/api/campaigns/20/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNoContent());
        verify(campagneService).changerStatut(20L, 1L, CampagneStatus.ACTIVE);
    }

    @Test
    void changeStatusShouldReturn409WhenTransitionIsForbidden() throws Exception {
        // Given
        doThrow(new CampagneStatusConflictException("Impossible d'activer une campagne expirée"))
                .when(campagneService).changerStatut(20L, 1L, CampagneStatus.ACTIVE);

        // When / Then
        mockMvc.perform(patch("/api/campaigns/20/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("Impossible d'activer une campagne expirée"))
                .andExpect(jsonPath("$.error").value("CAMPAGNE_STATUS_CONFLICT"));
    }

    @Test
    void changeStatusShouldReturn404WhenCampaignDoesNotExist() throws Exception {
        // Given
        doThrow(new CampagneNotFoundException("Campagne introuvable : 99"))
                .when(campagneService).changerStatut(99L, 1L, CampagneStatus.PAUSED);

        // When / Then
        mockMvc.perform(patch("/api/campaigns/99/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("CAMPAGNE_NOT_FOUND"));
    }

    @Test
    void changeStatusShouldReturn400WhenStatusIsMissing() throws Exception {
        mockMvc.perform(patch("/api/campaigns/20/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.status").exists());
        verify(campagneService, never()).changerStatut(any(), any(), any());
    }

    @Test
    void changeStatusShouldReturn403WhenCallerDoesNotOwnTheCampaign() throws Exception {
        // Given : le service détecte que la campagne appartient à un autre annonceur
        doThrow(new AccessDeniedException("Not the owner of this offer"))
                .when(campagneService).changerStatut(20L, 1L, CampagneStatus.PAUSED);

        // When / Then
        mockMvc.perform(patch("/api/campaigns/20/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void listShouldOnlyAskForTheCallersCampaigns() throws Exception {
        when(campagneService.listerCampagnes(eq(1L), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/campaigns")).andExpect(status().isOk());

        verify(campagneService).listerCampagnes(eq(1L), isNull(), any(Pageable.class));
    }

    @Test
    @WithAccessToken(profileId = 1000, role = ProfileRole.ADMIN)
    void listShouldGiveAllCampaignsToAdmin() throws Exception {
        when(campagneService.listerCampagnes(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/campaigns")).andExpect(status().isOk());

        verify(campagneService).listerCampagnes(isNull(), isNull(), any(Pageable.class));
    }
}
