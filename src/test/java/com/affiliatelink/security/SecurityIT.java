package com.affiliatelink.security;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.AbstractPostgresIT;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.SecretKey;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La chaîne de filtres complète, avec de vrais tokens : application démarrée entièrement,
 * PostgreSQL réel. Vérifie les réponses 401 / 403 et leur format ProblemDetail.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIT extends AbstractPostgresIT {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JwtService jwtService;

    /** La vraie clé de l'application (profil test), pour fabriquer des tokens "piégés". */
    @Autowired
    protected SecretKey jwtSecretKey;

    protected String bearer(long profileId, ProfileRole role) {
        return "Bearer " + jwtService.generateAccessToken(profileId, role);
    }

    protected String admin() {
        return bearer(1_000, ProfileRole.ADMIN);
    }

    /** Inscrit un advertiser (mot de passe MotDePasse123) et le fait activer par l'admin. */
    protected long activeAdvertiser(String email) throws Exception {
        String body = mockMvc.perform(post("/api/advertisers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"MotDePasse123","companyName":"YouCode",
                                 "sector":"TECH","website":"https://youcode.ma"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        mockMvc.perform(patch("/api/admin/profiles/{id}/activate", id).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(status().isOk());
        return id;
    }

    /** Login réel : renvoie le JSON de réponse (accessToken, refreshToken...). */
    protected String login(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"MotDePasse123\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    protected ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }

    protected static String field(String json, String name) {
        return JsonPath.read(json, "$." + name);
    }

    @Nested
    class Authentication {

        @Test
        void protectedRouteWithoutTokenShouldReturn401AuthenticationRequired() throws Exception {
            mockMvc.perform(get("/api/offres"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.title").value("Unauthorized"))
                    .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"))
                    .andExpect(jsonPath("$.instance").value("/api/offres"));
        }

        @Test
        void protectedRouteWithGarbageTokenShouldReturn401InvalidToken() throws Exception {
            mockMvc.perform(get("/api/offres").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                    .andExpect(jsonPath("$.error").value("INVALID_TOKEN"));
        }

        @Test
        void protectedRouteWithExpiredTokenShouldReturn401InvalidToken() throws Exception {
            String expired = Jwts.builder()
                    .issuer("affiliatelink").subject("3").claim("role", "ADVERTISER")
                    .expiration(new Date(System.currentTimeMillis() - 60_000))
                    .signWith(jwtSecretKey, Jwts.SIG.HS256)
                    .compact();

            mockMvc.perform(get("/api/offres").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("INVALID_TOKEN"));
        }

        @Test
        void protectedRouteWithValidTokenShouldPassTheFilterChain() throws Exception {
            mockMvc.perform(get("/api/offres").header(HttpHeaders.AUTHORIZATION, bearer(3, ProfileRole.PUBLISHER)))
                    .andExpect(status().isOk());
        }

        @Test
        void publicRouteShouldStayReachableEvenWithAnInvalidToken() throws Exception {
            // Le filtre n'interdit rien : une route publique ignore un token expiré.
            mockMvc.perform(post("/api/auth/login")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer abc.def")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nobody@example.com\",\"password\":\"x\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));
        }

        @Test
        void registrationShouldStayPublic() throws Exception {
            mockMvc.perform(post("/api/publishers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }
    }

    @Nested
    class Refresh {

        @Test
        void refreshShouldIssueANewPairAndTheNewAccessTokenShouldWork() throws Exception {
            activeAdvertiser("refresh@youcode.ma");
            String tokens = login("refresh@youcode.ma");

            String renewed = refresh(field(tokens, "refreshToken"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(900))
                    .andReturn().getResponse().getContentAsString();

            assertThat(field(renewed, "refreshToken")).isNotEqualTo(field(tokens, "refreshToken"));
            mockMvc.perform(get("/api/offres")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + field(renewed, "accessToken")))
                    .andExpect(status().isOk());
        }

        @Test
        void refreshTokenShouldBeStoredOnlyAsAHash() throws Exception {
            activeAdvertiser("hash@youcode.ma");
            String raw = field(login("hash@youcode.ma"), "refreshToken");

            assertThat(jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM security_refresh_tokens WHERE token_hash = ?", Integer.class, raw))
                    .isZero();
        }

        @Test
        void reusingARotatedTokenShouldBeRefusedAndKillTheWholeSession() throws Exception {
            activeAdvertiser("reuse@youcode.ma");
            String first = field(login("reuse@youcode.ma"), "refreshToken");
            String second = field(refresh(first).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(), "refreshToken");

            // Le 1er token, déjà consommé, est présenté une 2e fois (vol probable).
            refresh(first)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.error").value("INVALID_REFRESH_TOKEN"));

            // Toute la session est révoquée : même le token légitime le plus récent ne marche plus.
            refresh(second).andExpect(status().isUnauthorized());
        }

        @Test
        void reuseInOneSessionShouldNotAffectTheUsersOtherSessions() throws Exception {
            activeAdvertiser("devices@youcode.ma");
            String laptop = field(login("devices@youcode.ma"), "refreshToken");
            String phone = field(login("devices@youcode.ma"), "refreshToken");

            refresh(laptop).andExpect(status().isOk());
            refresh(laptop).andExpect(status().isUnauthorized()); // réutilisation sur le laptop

            refresh(phone).andExpect(status().isOk());
        }

        @Test
        void expiredRefreshTokenShouldBeRefused() throws Exception {
            activeAdvertiser("expired@youcode.ma");
            String raw = field(login("expired@youcode.ma"), "refreshToken");
            jdbcTemplate.update("UPDATE security_refresh_tokens SET expires_at = now() - interval '1 second'");

            refresh(raw)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("INVALID_REFRESH_TOKEN"));
        }

        @Test
        void unknownRefreshTokenShouldBeRefused() throws Exception {
            refresh("forged-token-value")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("INVALID_REFRESH_TOKEN"));
        }

        @Test
        void missingRefreshTokenShouldBeA400() throws Exception {
            mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        void suspendedAccountShouldNotRenewAndItsSessionShouldBeRevoked() throws Exception {
            long id = activeAdvertiser("suspended@youcode.ma");
            String raw = field(login("suspended@youcode.ma"), "refreshToken");
            mockMvc.perform(patch("/api/admin/profiles/{id}/suspend", id).header(HttpHeaders.AUTHORIZATION, admin()))
                    .andExpect(status().isOk());

            refresh(raw)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("ACCOUNT_NOT_ACTIVE"));
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM security_refresh_tokens WHERE revoked_at IS NULL", Integer.class))
                    .isZero();
        }
    }

    @Nested
    class Logout {

        private org.springframework.test.web.servlet.ResultActions logout(String refreshToken) throws Exception {
            return mockMvc.perform(post("/api/auth/logout")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
        }

        @Test
        void afterLogoutTheRefreshTokenShouldNoLongerRenewTheSession() throws Exception {
            activeAdvertiser("logout@youcode.ma");
            String raw = field(login("logout@youcode.ma"), "refreshToken");

            logout(raw).andExpect(status().isNoContent());

            refresh(raw)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("INVALID_REFRESH_TOKEN"));
        }

        @Test
        void logoutShouldRevokeTheWholeSessionIncludingRotatedTokens() throws Exception {
            activeAdvertiser("chain@youcode.ma");
            String first = field(login("chain@youcode.ma"), "refreshToken");
            String current = field(refresh(first).andReturn().getResponse().getContentAsString(), "refreshToken");

            logout(current).andExpect(status().isNoContent());

            assertThat(jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM security_refresh_tokens WHERE revoked_at IS NULL", Integer.class))
                    .isZero();
        }

        @Test
        void logoutShouldBeIdempotentAndRevealNothing() throws Exception {
            activeAdvertiser("twice@youcode.ma");
            String raw = field(login("twice@youcode.ma"), "refreshToken");

            logout(raw).andExpect(status().isNoContent());
            logout(raw).andExpect(status().isNoContent());
            logout("never-issued").andExpect(status().isNoContent());
        }

        @Test
        void logoutShouldNotCloseTheUsersOtherSessions() throws Exception {
            activeAdvertiser("multi@youcode.ma");
            String laptop = field(login("multi@youcode.ma"), "refreshToken");
            String phone = field(login("multi@youcode.ma"), "refreshToken");

            logout(laptop).andExpect(status().isNoContent());

            refresh(phone).andExpect(status().isOk());
        }

        @Test
        void accessTokenStaysValidUntilItExpiresAfterLogout() throws Exception {
            // Limite assumée et documentée d'un access token stateless : il ne peut pas être
            // révoqué ; sa durée de vie courte (15 min) borne le risque.
            activeAdvertiser("stateless@youcode.ma");
            String tokens = login("stateless@youcode.ma");

            logout(field(tokens, "refreshToken")).andExpect(status().isNoContent());

            mockMvc.perform(get("/api/offres")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + field(tokens, "accessToken")))
                    .andExpect(status().isOk());
        }
    }

    /** US6 : chaque rôle n'accède qu'aux routes prévues ; refus en 403 (identité connue) ou 401 (anonyme). */
    @Nested
    class Authorization {

        private ResultActions getAs(String url, String bearer) throws Exception {
            return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer));
        }

        @Test
        void anonymousOnAnAdminRouteShouldGet401NotA403() throws Exception {
            mockMvc.perform(patch("/api/admin/profiles/{id}/activate", 1))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("AUTHENTICATION_REQUIRED"));
        }

        @Test
        void nonAdminShouldBeForbiddenOnAdminRoutes() throws Exception {
            mockMvc.perform(patch("/api/admin/profiles/{id}/activate", 1)
                            .header(HttpHeaders.AUTHORIZATION, bearer(5, ProfileRole.ADVERTISER)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
        }

        @Test
        void profileDirectoriesShouldBeReservedToAdmin() throws Exception {
            getAs("/api/advertisers", bearer(5, ProfileRole.ADVERTISER)).andExpect(status().isForbidden());
            getAs("/api/publishers", bearer(5, ProfileRole.PUBLISHER)).andExpect(status().isForbidden());
            getAs("/api/advertisers", admin()).andExpect(status().isOk());
            getAs("/api/publishers", admin()).andExpect(status().isOk());
        }

        @Test
        void aProfileShouldReadItsOwnFileButNotSomeoneElses() throws Exception {
            long id = activeAdvertiser("self@youcode.ma");
            String self = bearer(id, ProfileRole.ADVERTISER);

            getAs("/api/advertisers/" + id, self).andExpect(status().isOk());
            getAs("/api/advertisers/" + (id + 1), self)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
            getAs("/api/advertisers/" + id, admin()).andExpect(status().isOk());
        }

        @Test
        void publisherShouldNotManageOffersOrCampaigns() throws Exception {
            String publisher = bearer(7, ProfileRole.PUBLISHER);

            mockMvc.perform(post("/api/offres").header(HttpHeaders.AUTHORIZATION, publisher)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/campaigns/{id}/status", 1).header(HttpHeaders.AUTHORIZATION, publisher)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                    .andExpect(status().isForbidden());
            getAs("/api/campaigns", publisher).andExpect(status().isForbidden());
        }

        @Test
        void adminShouldNotActAsAnAdvertiser() throws Exception {
            // Refus avant même la validation du corps : l'autorisation passe avant le contrôleur.
            mockMvc.perform(post("/api/offres").header(HttpHeaders.AUTHORIZATION, admin())
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void everyRoleShouldBrowseTheOfferCatalog() throws Exception {
            for (ProfileRole role : ProfileRole.values()) {
                getAs("/api/offres", bearer(9, role)).andExpect(status().isOk());
            }
            getAs("/api/campaigns", bearer(9, ProfileRole.ADVERTISER)).andExpect(status().isOk());
            getAs("/api/campaigns", admin()).andExpect(status().isOk());
        }

        @Test
        void anUnlistedRouteShouldBeDeniedByDefault() throws Exception {
            getAs("/api/unknown", admin()).andExpect(status().isForbidden());
        }
    }
}
