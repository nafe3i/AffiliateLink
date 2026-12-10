package com.affiliatelink.profile.controller;

import com.affiliatelink.security.config.SecurityConfig;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.WithAccessToken;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.exception.profil.EmailAlreadyExistsException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.profile.dto.advertiserDto.AdvetiserResponseDTO;
import com.affiliatelink.profile.dto.advertiserDto.CreateAdvertiserRequestDto;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.service.AdvertiserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Couche web de AdvertiserController (slice @WebMvcTest) : sérialisation JSON,
 * validation Bean Validation, codes HTTP et contenu du ProblemDetail.
 * Le service est simulé (@MockitoBean) : aucune base n'est démarrée.
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(AdvertiserController.class)
@WithAccessToken(role = ProfileRole.ADMIN) // identité par défaut des requêtes de cette classe
class AdvertiserControllerIT {

    private static final String VALID_BODY = """
            {"email":"adv@example.com","password":"MotDePasse123","companyName":"YouCode",
             "sector":"TECH","website":"https://example.com"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // requis par SecurityConfig (filtre JWT) ; jamais appelé : aucune requête n'a d'en-tête Bearer
    private JwtService jwtService;

    @MockitoBean
    private AdvertiserService advertiserService;

    @Test
    void createShouldReturn201WithPendingAdvertiser() throws Exception {
        // Given
        when(advertiserService.createAdvertiser(any(CreateAdvertiserRequestDto.class)))
                .thenReturn(new AdvetiserResponseDTO(1L, "adv@example.com", "YouCode", "TECH",
                        "https://example.com", ProfileStatus.PENDING));

        // When / Then
        mockMvc.perform(post("/api/advertisers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("adv@example.com"))
                .andExpect(jsonPath("$.profileStatus").value("PENDING"));
    }

    @Test
    void createShouldReturn400ProblemDetailWhenBodyIsInvalid() throws Exception {
        // Given : email invalide et companyName vide
        String body = """
                {"email":"pas-un-email","password":"court","companyName":"",
                 "sector":"TECH","website":"https://example.com"}
                """;

        // When / Then
        mockMvc.perform(post("/api/advertisers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.companyName").exists())
                // "court" fait moins de 8 caractères
                .andExpect(jsonPath("$.fields.password").exists());
        verify(advertiserService, never()).createAdvertiser(any());
    }

    @Test
    void createShouldReturn409ProblemDetailWhenEmailAlreadyUsed() throws Exception {
        // Given
        when(advertiserService.createAdvertiser(any(CreateAdvertiserRequestDto.class)))
                .thenThrow(new EmailAlreadyExistsException("Email already exists."));

        // When / Then
        mockMvc.perform(post("/api/advertisers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("Email already exists."))
                .andExpect(jsonPath("$.error").value("EMAIL_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.instance").value("/api/advertisers"));
    }

    @Test
    void getShouldReturn200WithAdvertiser() throws Exception {
        // Given
        when(advertiserService.getAdvertiser(1L))
                .thenReturn(new AdvetiserResponseDTO(1L, "adv@example.com", "YouCode", "TECH",
                        "https://example.com", ProfileStatus.ACTIVE));

        // When / Then
        mockMvc.perform(get("/api/advertisers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("YouCode"));
    }

    @Test
    void getShouldReturn404ProblemDetailWhenAdvertiserDoesNotExist() throws Exception {
        // Given
        when(advertiserService.getAdvertiser(99L))
                .thenThrow(new ProfileNotFoundException("Advertiser not found : 99"));

        // When / Then
        mockMvc.perform(get("/api/advertisers/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Advertiser not found : 99"))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }

    @Test
    void getShouldReturn400WhenIdIsNotANumber() throws Exception {
        mockMvc.perform(get("/api/advertisers/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_PARAMETER"));
    }
}
