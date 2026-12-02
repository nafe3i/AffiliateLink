package com.affiliatelink.offre.repository;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.offre.dto.CampagneStats;
import com.affiliatelink.offre.entity.Campagne;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.enums.CampagneStatus;
import com.affiliatelink.offre.entity.enums.PayoutModel;
import com.affiliatelink.support.DatabaseCleaner;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Requêtes du CampagneRepository (méthodes dérivées, JPQL, projection DTO)
 * et contraintes SQL des migrations Flyway, sur une vraie base PostgreSQL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CampagneRepositoryIT implements PostgresContainer {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private CampagneRepository campagneRepository;
    @Autowired
    private OffreRepository offreRepository;

    private Offre offreA; // advertiser 1
    private Offre offreB; // advertiser 1
    private Offre offreC; // advertiser 2

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @BeforeEach
    void givenOffers() {
        // Base vide (annulée avec la transaction du test) : indépendance vis-à-vis des autres *IT.
        DatabaseCleaner.clean(jdbcTemplate);
        offreA = offreRepository.save(new Offre(1L, "Offre A", null, "https://a.example", Niche.TECH));
        offreB = offreRepository.save(new Offre(1L, "Offre B", null, "https://b.example", Niche.TECH));
        offreC = offreRepository.save(new Offre(2L, "Offre C", null, "https://c.example", Niche.FOOD));
    }

    private Campagne campagne(Offre offre, String name, CampagneStatus status) {
        Campagne campagne = new Campagne(offre, name, TODAY, TODAY.plusDays(30),
                new BigDecimal("100.00"), PayoutModel.CPC, new BigDecimal("1.00"));
        ReflectionTestUtils.setField(campagne, "status", status);
        return campagneRepository.saveAndFlush(campagne);
    }

    @Test
    void findByStatusShouldReturnPagedCampaignsOfThatStatus() {
        // Given
        campagne(offreA, "A1", CampagneStatus.ACTIVE);
        campagne(offreA, "A2", CampagneStatus.PAUSED);
        campagne(offreB, "B1", CampagneStatus.PAUSED);
        campagne(offreC, "C1", CampagneStatus.PAUSED);

        // When
        Page<Campagne> page = campagneRepository.findByStatus(CampagneStatus.PAUSED,
                PageRequest.of(0, 2, Sort.by("name")));

        // Then
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(Campagne::getName).containsExactly("A2", "B1");
    }

    @Test
    void findByOffreIdAndStatusAndIdNotShouldExcludeGivenCampaign() {
        // Given
        Campagne active = campagne(offreA, "A1", CampagneStatus.ACTIVE);
        Campagne draft = campagne(offreA, "A2", CampagneStatus.DRAFT);
        campagne(offreB, "B1", CampagneStatus.ACTIVE);

        // When / Then
        assertThat(campagneRepository.findByOffre_IdAndStatusAndIdNot(
                offreA.getId(), CampagneStatus.ACTIVE, draft.getId())).containsExactly(active);
        assertThat(campagneRepository.findByOffre_IdAndStatusAndIdNot(
                offreA.getId(), CampagneStatus.ACTIVE, active.getId())).isEmpty();
    }

    @Test
    void findOffreIdByCampagneIdShouldUseJpqlQuery() {
        // Given
        Campagne campagne = campagne(offreB, "B1", CampagneStatus.DRAFT);

        // When / Then
        assertThat(campagneRepository.findOffreIdByCampagneId(campagne.getId())).contains(offreB.getId());
        assertThat(campagneRepository.findOffreIdByCampagneId(9_999L)).isEmpty();
    }

    @Test
    void findByOffreAdvertiserIdAndStatusShouldSpanAllOffersOfAdvertiser() {
        // Given
        Campagne a = campagne(offreA, "A1", CampagneStatus.ACTIVE);
        Campagne b = campagne(offreB, "B1", CampagneStatus.ACTIVE);
        campagne(offreA, "A2", CampagneStatus.PAUSED);
        campagne(offreC, "C1", CampagneStatus.ACTIVE); // autre advertiser

        // When / Then
        assertThat(campagneRepository.findByOffre_AdvertiserIdAndStatus(1L, CampagneStatus.ACTIVE))
                .containsExactlyInAnyOrder(a, b);
    }

    @Test
    void findByOffreIdOrderByIdDescShouldReturnMostRecentFirst() {
        // Given
        Campagne first = campagne(offreA, "A1", CampagneStatus.DRAFT);
        Campagne second = campagne(offreA, "A2", CampagneStatus.DRAFT);

        // When / Then
        assertThat(campagneRepository.findByOffre_IdOrderByIdDesc(offreA.getId()))
                .containsExactly(second, first);
    }

    @Test
    void findCampagneByStatussShouldProjectStatsOfAdvertiser() {
        // Given
        campagne(offreA, "A1", CampagneStatus.ACTIVE);
        campagne(offreC, "C1", CampagneStatus.DRAFT);

        // When / Then
        assertThat(campagneRepository.findCampagneByStatuss(1L))
                .containsExactly(new CampagneStats("A1", CampagneStatus.ACTIVE, "Offre A"));
    }

    @Test
    @DisplayName("Index unique V4 : deux campagnes ACTIVE sur la même offre sont refusées par la base")
    void databaseShouldRejectTwoActiveCampaignsOnSameOffer() {
        // Given
        campagne(offreA, "A1", CampagneStatus.ACTIVE);

        // When / Then
        assertThatThrownBy(() -> campagne(offreA, "A2", CampagneStatus.ACTIVE))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseShouldAllowOneActiveCampaignPerOffer() {
        campagne(offreA, "A1", CampagneStatus.ACTIVE);
        campagne(offreB, "B1", CampagneStatus.ACTIVE);

        assertThat(campagneRepository.findByStatus(CampagneStatus.ACTIVE, PageRequest.of(0, 10)))
                .hasSize(2);
    }
}
