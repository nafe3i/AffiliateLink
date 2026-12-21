package com.affiliatelink.security;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.AbstractPostgresIT;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Brief 3, US4 : qui peut lire quoi sous /actuator.
 * Application complète + PostgreSQL réel : l'indicateur "db" interroge une vraie base.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ActuatorIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    private String bearer(ProfileRole role) {
        return "Bearer " + jwtService.generateAccessToken(1_000L, role);
    }

    @Nested
    class Health {

        @Test
        void healthShouldBePublicAndHideDetailsFromAnonymous() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    // Sans rôle ADMIN : aucun détail sur la base ou le disque.
                    .andExpect(jsonPath("$.components").doesNotExist());
        }

        @Test
        void adminShouldSeeTheDetailOfEachCheck() throws Exception {
            mockMvc.perform(get("/actuator/health").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.components.db.status").value("UP"))
                    .andExpect(jsonPath("$.components.diskSpace.status").value("UP"));
        }

        @Test
        void livenessShouldBePublicAndNotDependOnTheDatabase() throws Exception {
            mockMvc.perform(get("/actuator/health/liveness").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components.livenessState").exists())
                    // Règle clé : une panne de PostgreSQL ne doit pas faire redémarrer l'application.
                    .andExpect(jsonPath("$.components.db").doesNotExist());
        }

        @Test
        void readinessShouldBePublicAndIncludeTheDatabase() throws Exception {
            mockMvc.perform(get("/actuator/health/readiness"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));

            mockMvc.perform(get("/actuator/health/readiness").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                    .andExpect(jsonPath("$.components.readinessState.status").value("UP"))
                    .andExpect(jsonPath("$.components.db.status").value("UP"));
        }
    }

    @Nested
    class Info {

        @Test
        void infoShouldBePublicAndDescribeTheApplication() throws Exception {
            mockMvc.perform(get("/actuator/info"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.app.name").value("AffiliateLink"))
                    .andExpect(jsonPath("$.app.description").isNotEmpty())
                    .andExpect(jsonPath("$.app.contact").isNotEmpty())
                    .andExpect(jsonPath("$.app.developer").isNotEmpty())
                    // Version lue dans le pom par le goal build-info, jamais recopiée à la main.
                    .andExpect(jsonPath("$.build.version").isNotEmpty());
        }
    }

    @Nested
    class Metrics {

        @Test
        void anonymousShouldGet401() throws Exception {
            mockMvc.perform(get("/actuator/metrics"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void nonAdminShouldGet403() throws Exception {
            mockMvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADVERTISER)))
                    .andExpect(status().isForbidden());
        }

        @Test
        void adminShouldReadTheMetrics() throws Exception {
            mockMvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.names").isArray());

            mockMvc.perform(get("/actuator/metrics/jvm.memory.used").header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("jvm.memory.used"));
        }

        @Test
        void theSixBusinessMetricsShouldBePublishedFromStartup() throws Exception {
            // US5 : créées au démarrage (à zéro), donc visibles avant le premier événement.
            for (String name : new String[]{"affiliate.clics", "affiliate.postbacks", "affiliate.postbacks.limites",
                    "affiliate.commissions", "affiliate.commissions.decisions", "affiliate.campagnes.pauses"}) {
                mockMvc.perform(get("/actuator/metrics/" + name).header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.name").value(name));
            }
        }
    }

    @Nested
    class Sensitive {

        @Test
        void nonExposedEndpointsShouldStayClosedEvenForAnAdmin() throws Exception {
            // env et heapdump ne sont pas exposés, et la sécurité les refuse avant même Actuator.
            for (String path : new String[]{"/actuator/env", "/actuator/heapdump", "/actuator/configprops"}) {
                mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
                mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(ProfileRole.ADMIN)))
                        .andExpect(status().isForbidden());
            }
        }
    }
}
