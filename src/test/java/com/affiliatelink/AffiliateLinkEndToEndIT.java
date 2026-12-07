package com.affiliatelink;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.support.AbstractPostgresIT;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours de bout en bout, sans aucun mock : HTTP (MockMvc) -> contrôleurs -> services
 * -> JPA -> PostgreSQL (Testcontainers) -> événements Spring Modulith entre modules.
 *
 * La base est vidée avant chaque test : chaque parcours crée ses propres données.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AffiliateLinkEndToEndIT extends AbstractPostgresIT {

    /** Identifiant arbitraire : le filtre JWT est stateless, il ne relit pas l'admin en base. */
    private static final long ADMIN_ID = 1_000L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    /** En-tête Authorization avec un VRAI access token signé : la requête traverse le vrai filtre JWT. */
    private String bearer(long profileId, ProfileRole role) {
        return "Bearer " + jwtService.generateAccessToken(profileId, role);
    }

    private String admin() {
        return bearer(ADMIN_ID, ProfileRole.ADMIN);
    }

    private String advertiser(long advertiserId) {
        return bearer(advertiserId, ProfileRole.ADVERTISER);
    }

    // =====================================================================
    // Étapes réutilisables (appels HTTP réels)
    // =====================================================================

    private ResultActions registerAdvertiser(String email) throws Exception {
        return mockMvc.perform(post("/api/advertisers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"MotDePasse123","companyName":"YouCode",
                         "sector":"TECH","website":"https://youcode.ma"}
                        """.formatted(email)));
    }

    private long registerActiveAdvertiser(String email) throws Exception {
        long id = idOf(registerAdvertiser(email).andExpect(status().isCreated()));
        // L'admin active le compte : PENDING -> ACTIVE
        mockMvc.perform(patch("/api/admin/profiles/{id}/activate", id).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        return id;
    }

    private long createOffer(long advertiserId, String title, String niche, String tagsJson) throws Exception {
        return idOf(mockMvc.perform(post("/api/offres")
                        .header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"desc",
                                 "landingUrl":"https://example.com","niche":"%s","tags":%s}
                                """.formatted(title, niche, tagsJson)))
                .andExpect(status().isCreated()));
    }

    private long createCampaign(long advertiserId, long offerId, String name) throws Exception {
        LocalDate today = LocalDate.now();
        return idOf(mockMvc.perform(post("/api/offres/{id}/campaigns", offerId)
                        .header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","startDate":"%s","endDate":"%s",
                                 "budget":1000.00,"payoutModel":"CPA_PERCENT","payoutValue":15}
                                """.formatted(name, today.minusDays(1), today.plusDays(30))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT")));
    }

    private ResultActions changeCampaignStatus(long advertiserId, long campaignId, String status) throws Exception {
        return mockMvc.perform(patch("/api/campaigns/{id}/status", campaignId)
                .header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\"}".formatted(status)));
    }

    private String campaignStatus(long campaignId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM offre_campagnes WHERE id = ?", String.class, campaignId);
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    // =====================================================================
    // Parcours
    // =====================================================================

    @Test
    @DisplayName("Inscription d'un advertiser (PENDING) puis consultation de son profil")
    void registerAdvertiserThenReadProfile() throws Exception {
        // When
        long id = idOf(registerAdvertiser("adv@youcode.ma")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profileStatus").value("PENDING")));

        // Then
        mockMvc.perform(get("/api/advertisers/{id}", id).header(HttpHeaders.AUTHORIZATION, advertiser(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("adv@youcode.ma"))
                .andExpect(jsonPath("$.companyName").value("YouCode"))
                .andExpect(jsonPath("$.profileStatus").value("PENDING"));
    }

    @Test
    @DisplayName("Un profil inexistant renvoie 404 au format ProblemDetail")
    void unknownProfileShouldReturn404() throws Exception {
        mockMvc.perform(get("/api/advertisers/{id}", 9_999).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
    }

    @Test
    @DisplayName("Double inscription avec le même email : 409 et aucun second profil créé")
    void duplicateRegistrationShouldReturn409AndCreateNothing() throws Exception {
        // Given
        registerAdvertiser("dup@youcode.ma").andExpect(status().isCreated());

        // When / Then
        registerAdvertiser("dup@youcode.ma")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.error").value("EMAIL_ALREADY_EXISTS"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM profile_profiles WHERE email = 'dup@youcode.ma'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Une offre est refusée si l'advertiser est inexistant (404) ou non actif (409)")
    void offerShouldBeRefusedForUnknownOrInactiveAdvertiser() throws Exception {
        // Given
        long pendingId = idOf(registerAdvertiser("pending@youcode.ma").andExpect(status().isCreated()));
        String body = """
                {"title":"Offre","landingUrl":"https://example.com",
                 "niche":"TECH","tags":[]}
                """;

        // When / Then
        mockMvc.perform(post("/api/offres").header(HttpHeaders.AUTHORIZATION, advertiser(9_999))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/offres").header(HttpHeaders.AUTHORIZATION, advertiser(pendingId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ADVERTISER_NOT_ACTIVE"));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM offre_offres", Integer.class)).isZero();
    }

    @Test
    @DisplayName("Parcours campagne : une offre, deux campagnes, activations successives")
    void campaignLifecycleShouldKeepOnlyOneActiveCampaignPerOffer() throws Exception {
        // Given
        long advertiserId = registerActiveAdvertiser("camp@youcode.ma");
        long offerId = createOffer(advertiserId, "Offre Java", "TECH", "[\"Java\"]");
        long first = createCampaign(advertiserId, offerId, "Campagne 1");
        long second = createCampaign(advertiserId, offerId, "Campagne 2");

        // When : activation de la 1re
        changeCampaignStatus(advertiserId, first, "ACTIVE").andExpect(status().isNoContent());

        // Then
        assertThat(campaignStatus(first)).isEqualTo("ACTIVE");
        assertThat(campaignStatus(second)).isEqualTo("DRAFT");

        // When : activation de la 2e -> la 1re passe automatiquement en PAUSED
        changeCampaignStatus(advertiserId, second, "ACTIVE").andExpect(status().isNoContent());

        // Then
        assertThat(campaignStatus(first)).isEqualTo("PAUSED");
        assertThat(campaignStatus(second)).isEqualTo("ACTIVE");

        // Et une transition interdite (retour à DRAFT) est refusée en 409
        changeCampaignStatus(advertiserId, second, "DRAFT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CAMPAGNE_STATUS_CONFLICT"));

        // La consultation de l'offre montre les deux campagnes, la plus récente d'abord
        mockMvc.perform(get("/api/offres/{id}", offerId).header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", contains("java")))
                .andExpect(jsonPath("$.campagnes[0].id").value(second))
                .andExpect(jsonPath("$.campagnes[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.campagnes[1].status").value("PAUSED"));
    }

    @Test
    @DisplayName("Recherche paginée des offres : filtre, page, taille et tri")
    void pagedOfferSearch() throws Exception {
        // Given
        long advertiserId = registerActiveAdvertiser("search@youcode.ma");
        createOffer(advertiserId, "Alpha Java", "TECH", "[\"JAVA\",\"Spring\"]");
        createOffer(advertiserId, "Bravo Java", "TECH", "[\"java\"]");
        createOffer(advertiserId, "Charlie Java", "TECH", "[\"java\"]");
        createOffer(advertiserId, "Delta Jeux", "GAMING", "[\"console\"]");

        // When / Then : tag "java" (3 offres), page 1 de taille 2, tri par titre croissant
        mockMvc.perform(get("/api/offres")
                        .header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId))
                        .param("tag", "Java")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Charlie Java"))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Tags partagés : "java" n'existe qu'une fois en base malgré 3 offres
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM offre_tags WHERE name = 'java'", Integer.class)).isEqualTo(1);

        // Tri interdit -> 400 ProblemDetail
        mockMvc.perform(get("/api/offres").header(HttpHeaders.AUTHORIZATION, advertiser(advertiserId)).param("sort", "niche"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Suspension d'un advertiser : ses campagnes actives passent en PAUSED")
    void suspendingAdvertiserShouldPauseItsActiveCampaigns() throws Exception {
        // Given : un advertiser avec 2 offres, chacune avec une campagne ACTIVE
        long advertiserId = registerActiveAdvertiser("susp@youcode.ma");
        long campaignA = createCampaign(advertiserId, createOffer(advertiserId, "Offre A", "TECH", "[]"), "A");
        long campaignB = createCampaign(advertiserId, createOffer(advertiserId, "Offre B", "FOOD", "[]"), "B");
        changeCampaignStatus(advertiserId, campaignA, "ACTIVE").andExpect(status().isNoContent());
        changeCampaignStatus(advertiserId, campaignB, "ACTIVE").andExpect(status().isNoContent());

        // When : l'admin suspend l'advertiser (ACTIVE -> SUSPENDED)
        mockMvc.perform(patch("/api/admin/profiles/{id}/suspend", advertiserId).header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        // Then : le listener du module offre est asynchrone -> on attend l'état final
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(campaignStatus(campaignA)).isEqualTo("PAUSED");
            assertThat(campaignStatus(campaignB)).isEqualTo("PAUSED");
        });

        // Et l'advertiser suspendu ne peut plus réactiver une campagne
        changeCampaignStatus(advertiserId, campaignA, "ACTIVE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ADVERTISER_NOT_ACTIVE"));
    }

    @Test
    @DisplayName("Propriété : un advertiser ne touche ni aux offres ni aux campagnes d'un autre (403)")
    void advertiserShouldNotManageAnotherAdvertisersResources() throws Exception {
        // Given : A possède une offre et une campagne ; B est un autre advertiser actif
        long ownerId = registerActiveAdvertiser("owner@youcode.ma");
        long intruderId = registerActiveAdvertiser("intruder@youcode.ma");
        long offerId = createOffer(ownerId, "Offre de A", "TECH", "[]");
        long campaignId = createCampaign(ownerId, offerId, "Campagne de A");

        // When / Then : B tente de modifier l'offre, d'y ajouter une campagne, d'activer la campagne
        mockMvc.perform(put("/api/offres/{id}", offerId).header(HttpHeaders.AUTHORIZATION, advertiser(intruderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Piratée","landingUrl":"https://evil.example.com","niche":"TECH","tags":[]}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/offres/{id}/campaigns", offerId)
                        .header(HttpHeaders.AUTHORIZATION, advertiser(intruderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Intruse","startDate":"%s","endDate":"%s",
                                 "budget":10,"payoutModel":"CPC","payoutValue":1}
                                """.formatted(LocalDate.now(), LocalDate.now().plusDays(5))))
                .andExpect(status().isForbidden());
        changeCampaignStatus(intruderId, campaignId, "ACTIVE").andExpect(status().isForbidden());

        // Rien n'a changé en base
        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM offre_offres WHERE id = ?", String.class, offerId)).isEqualTo("Offre de A");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM offre_campagnes WHERE id = ?", String.class, campaignId)).isEqualTo("DRAFT");

        // Et chacun ne voit que ses campagnes ; l'admin les voit toutes
        mockMvc.perform(get("/api/campaigns").header(HttpHeaders.AUTHORIZATION, advertiser(intruderId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/campaigns").header(HttpHeaders.AUTHORIZATION, advertiser(ownerId)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/campaigns").header(HttpHeaders.AUTHORIZATION, admin()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
