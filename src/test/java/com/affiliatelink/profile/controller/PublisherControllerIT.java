package com.affiliatelink.profile.controller;

import com.affiliatelink.security.config.SecurityConfig;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.WithAccessToken;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.profil.EmailAlreadyExistsException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.profile.dto.publisherDto.CreatePublisherRequestDTO;
import com.affiliatelink.profile.dto.publisherDto.PublisherResponseDTO;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.service.PublisherService;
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
 * Couche web de PublisherContoller (nom de classe d'origine conservé) :
 * 201, 400, 404, 409 et contenu du ProblemDetail.
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(PublisherContoller.class)
@WithAccessToken(role = ProfileRole.ADMIN) // identité par défaut des requêtes de cette classe
class PublisherControllerIT {

    private static final String VALID_BODY = """
            {"email":"pub@example.com","password":"MotDePasse123","firstName":"Ali","lastName":"Amine",
             "niche":"TECH","bio":"Java","country":"Morocco"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // requis par SecurityConfig (filtre JWT) ; jamais appelé : aucune requête n'a d'en-tête Bearer
    private JwtService jwtService;

    @MockitoBean
    private PublisherService publisherService;

    @Test
    void createShouldReturn201WithPendingPublisher() throws Exception {
        // Given
        when(publisherService.createpublisher(any(CreatePublisherRequestDTO.class)))
                .thenReturn(new PublisherResponseDTO(3L, "pub@example.com", "Ali", "Amine",
                        Niche.TECH, "Java", "Morocco", ProfileStatus.PENDING, null));

        // When / Then
        mockMvc.perform(post("/api/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void createShouldReturn400WhenNicheIsUnknown() throws Exception {
        // Given : valeur d'enum inexistante -> JSON illisible
        String body = VALID_BODY.replace("\"TECH\"", "\"COOKING\"");

        // When / Then
        mockMvc.perform(post("/api/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_JSON"));
        verify(publisherService, never()).createpublisher(any());
    }

    @Test
    void createShouldReturn400WhenRequiredFieldsAreMissing() throws Exception {
        mockMvc.perform(post("/api/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.niche").exists());
    }

    @Test
    void createShouldReturn409WhenEmailAlreadyUsed() throws Exception {
        // Given
        when(publisherService.createpublisher(any(CreatePublisherRequestDTO.class)))
                .thenThrow(new EmailAlreadyExistsException("Email already exists."));

        // When / Then
        mockMvc.perform(post("/api/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Email already exists."))
                .andExpect(jsonPath("$.error").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void getShouldReturn404WhenPublisherDoesNotExist() throws Exception {
        // Given
        when(publisherService.getPublisher(99L))
                .thenThrow(new ProfileNotFoundException("Publisher not found : 99"));

        // When / Then
        mockMvc.perform(get("/api/publishers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Publisher not found : 99"))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }
}
