package com.affiliatelink.offre;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.entity.enums.PayoutModel;
import com.affiliatelink.offre.repository.CampagneRepository;
import com.affiliatelink.offre.repository.OffreRepository;
import com.affiliatelink.profile.ProfileApi;
import com.affiliatelink.profile.ProfileSuspended;
import com.affiliatelink.support.DatabaseCleaner;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test du module offre seul (@ApplicationModuleTest).
 *
 * Le module profile n'est pas démarré : son API (ProfileApi) est simulée.
 * On publie ProfileSuspended comme le ferait le module profile, et on vérifie
 * que le listener asynchrone (@ApplicationModuleListener) met en PAUSED
 * les campagnes ACTIVE de cet advertiser, et seulement elles.
 */
@ApplicationModuleTest
@ActiveProfiles("test")
class OffreModuleIT implements PostgresContainer {

    @MockitoBean
    private ProfileApi profileApi;

    @Autowired
    private OffreRepository offreRepository;
    @Autowired
    private CampagneRepository campagneRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.clean(jdbcTemplate);
    }

    private Campagne givenCampaign(Long advertiserId, CampagneStatus status) {
        Offre offre = offreRepository.save(
                new Offre(advertiserId, "Offre", null, "https://example.com", Niche.TECH));
        Campagne campagne = new Campagne(offre, "Campagne", LocalDate.now(), LocalDate.now().plusDays(30),
                new BigDecimal("100"), PayoutModel.CPC, new BigDecimal("1"));
        ReflectionTestUtils.setField(campagne, "status", status);
        return campagneRepository.save(campagne);
    }

    private CampagneStatus statusOf(Campagne campagne) {
        return campagneRepository.findById(campagne.getId()).orElseThrow().getStatus();
    }

    @Test
    @DisplayName("ProfileSuspended met en PAUSED les campagnes ACTIVE de l'advertiser suspendu")
    void profileSuspendedShouldPauseActiveCampaignsOfAdvertiser(Scenario scenario) {
        // Given
        Campagne active1 = givenCampaign(1L, CampagneStatus.ACTIVE);
        Campagne active2 = givenCampaign(1L, CampagneStatus.ACTIVE);
        Campagne draft = givenCampaign(1L, CampagneStatus.DRAFT);
        Campagne otherAdvertiser = givenCampaign(2L, CampagneStatus.ACTIVE);

        // When / Then : on attend que le listener asynchrone ait terminé
        scenario.publish(new ProfileSuspended(1L))
                .andWaitForStateChange(() -> statusOf(active1) == CampagneStatus.PAUSED
                        && statusOf(active2) == CampagneStatus.PAUSED, Boolean::booleanValue)
                .andVerify(done -> {
                    assertThat(statusOf(draft)).isEqualTo(CampagneStatus.DRAFT);
                    assertThat(statusOf(otherAdvertiser)).isEqualTo(CampagneStatus.ACTIVE);
                });
    }
}
