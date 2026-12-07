package com.affiliatelink.security;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.AbstractPostgresIT;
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

import javax.crypto.SecretKey;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
