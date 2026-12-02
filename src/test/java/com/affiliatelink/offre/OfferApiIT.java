package com.affiliatelink.offre;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.offre.CampagneNotFoundException;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.enums.PayoutModel;
import com.affiliatelink.offre.repository.CampagneRepository;
import com.affiliatelink.offre.repository.OffreRepository;
import com.affiliatelink.support.DatabaseCleaner;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * API publique du module offre (OfferApi), utilisée par les autres modules.
 *
 * Remplace l'ancien OfferApiTest qui lisait la campagne id=2 de la base locale
 * du développeur : il dépendait de données existantes et échouait ailleurs.
 * Ici, le test crée lui-même ses données.
 */
@SpringBootTest
@ActiveProfiles("test")
class OfferApiIT implements PostgresContainer {

    @Autowired
    private OfferApi offerApi;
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

    @Test
    void getCampaignShouldExposeIdOfferAndStatus() {
        // Given
        Offre offre = offreRepository.save(
                new Offre(1L, "Offre", null, "https://example.com", Niche.TECH));
        Campagne campagne = campagneRepository.save(new Campagne(offre, "Campagne",
                LocalDate.now(), LocalDate.now().plusDays(10),
                new BigDecimal("100"), PayoutModel.CPC, new BigDecimal("1")));

        // When
        CampaignInfo info = offerApi.getCampaign(campagne.getId());

        // Then
        assertThat(info.id()).isEqualTo(campagne.getId());
        assertThat(info.offreId()).isEqualTo(offre.getId());
        assertThat(info.status()).isEqualTo("DRAFT");
    }

    @Test
    void getCampaignShouldFailForUnknownCampaign() {
        assertThatThrownBy(() -> offerApi.getCampaign(999L))
                .isInstanceOf(CampagneNotFoundException.class);
    }
}
