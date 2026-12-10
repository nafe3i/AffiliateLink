package com.affiliatelink.profile.controller;

import com.affiliatelink.security.config.SecurityConfig;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.WithAccessToken;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.common.exception.profil.ProfileStatusConflictException;
import com.affiliatelink.profile.dto.ProfileDTO;
import com.affiliatelink.profile.entity.enums.ProfileStatus;
import com.affiliatelink.profile.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Couche web de AdminController (PATCH /activate et /suspend d'un profil).
 *
 * Ces endpoints ne créent rien (pas de 201) :
 * on vérifie 200, 409 (transition refusée par l'état actuel) et 404.
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(AdminController.class)
@WithAccessToken(role = ProfileRole.ADMIN) // identité par défaut des requêtes de cette classe
class AdminControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean // requis par SecurityConfig (filtre JWT) ; jamais appelé : aucune requête n'a d'en-tête Bearer
    private JwtService jwtService;

    @MockitoBean
    private ProfileService profileService;

    @Test
    void suspendShouldReturn200WithNewStatus() throws Exception {
        // Given
        when(profileService.suspendProfile(1L))
                .thenReturn(new ProfileDTO(1L, "adv@example.com", ProfileStatus.SUSPENDED));

        // When / Then
        mockMvc.perform(patch("/api/admin/profiles/1/suspend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
    }

    @Test
    void suspendShouldReturn404ProblemDetailWhenProfileDoesNotExist() throws Exception {
        // Given
        when(profileService.suspendProfile(99L))
                .thenThrow(new ProfileNotFoundException("Profile not found : 99"));

        // When / Then
        mockMvc.perform(patch("/api/admin/profiles/99/suspend"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Profile not found : 99"))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }

    @Test
    void activateShouldReturn409WhenTransitionIsRefused() throws Exception {
        // Given
        when(profileService.activateProfile(1L))
                .thenThrow(new ProfileStatusConflictException("Activation impossible depuis ACTIVE"));

        // When / Then
        mockMvc.perform(patch("/api/admin/profiles/1/activate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("PROFILE_STATUS_INVALID"));
    }
}
