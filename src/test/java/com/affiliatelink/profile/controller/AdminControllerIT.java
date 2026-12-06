package com.affiliatelink.profile.controller;

import com.affiliatelink.security.config.SecurityConfig;
import org.springframework.context.annotation.Import;

import com.affiliatelink.common.exception.profil.ProfileNotFoudException;
import com.affiliatelink.common.exception.profil.StatusCompteExcetion;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Couche web de AdminController (bascule ACTIVE <-> SUSPENDED d'un profil).
 *
 * Cet endpoint ne crée rien (pas de 201) et ne produit pas de 400 de transition :
 * on vérifie 200, 409 (transition refusée par l'état actuel) et 404.
 * Remarque d'audit : il modifie l'état avec un GET (voir rapport).
 */
@Import(SecurityConfig.class) // la vraie chaîne de sécurité, pas celle par défaut de Spring Boot
@WebMvcTest(AdminController.class)
class AdminControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileService profileService;

    @Test
    void changeStatusShouldReturn200WithNewStatus() throws Exception {
        // Given
        when(profileService.changeProfileStatus(1L))
                .thenReturn(new ProfileDTO(1L, "adv@example.com", ProfileStatus.SUSPENDED));

        // When / Then
        mockMvc.perform(get("/api/admin/profiles/1/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
    }

    @Test
    void changeStatusShouldReturn404ProblemDetailWhenProfileDoesNotExist() throws Exception {
        // Given
        when(profileService.changeProfileStatus(99L))
                .thenThrow(new ProfileNotFoudException("Profile not found : 99"));

        // When / Then
        mockMvc.perform(get("/api/admin/profiles/99/status"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Profile not found : 99"))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }

    @Test
    void changeStatusShouldReturn409WhenTransitionIsRefused() throws Exception {
        // Given
        when(profileService.changeProfileStatus(1L))
                .thenThrow(new StatusCompteExcetion("Activation impossible depuis ACTIVE"));

        // When / Then
        mockMvc.perform(get("/api/admin/profiles/1/status"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("PROFILE_STATUS_INVALID"));
    }
}
