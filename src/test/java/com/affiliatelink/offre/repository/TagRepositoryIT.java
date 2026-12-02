package com.affiliatelink.offre.repository;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.Tag;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tags en base : stockés en minuscules, uniques, et partagés entre offres
 * (une seule ligne dans offre_tags pour deux offres).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class TagRepositoryIT implements PostgresContainer {

    @Autowired
    private TagRepository tagRepository;
    @Autowired
    private OffreRepository offreRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @org.junit.jupiter.api.BeforeEach
    void cleanDatabase() {
        // Base vide (annulée avec la transaction du test) : indépendance vis-à-vis des autres *IT.
        com.affiliatelink.support.DatabaseCleaner.clean(jdbcTemplate);
    }

    @Test
    void tagShouldBeStoredLowercaseAndFoundByNormalizedName() {
        // Given
        tagRepository.saveAndFlush(new Tag("  JaVa "));

        // When / Then
        assertThat(tagRepository.findByName("java")).isPresent();
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM offre_tags", String.class))
                .isEqualTo("java");
    }

    @Test
    void databaseShouldRejectDuplicateTagName() {
        // Given
        tagRepository.saveAndFlush(new Tag("java"));

        // When / Then
        assertThatThrownBy(() -> tagRepository.saveAndFlush(new Tag("JAVA")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameTagShouldBeSharedBetweenTwoOffers() {
        // Given
        Tag java = tagRepository.save(new Tag("java"));
        Offre first = new Offre(1L, "Offre 1", null, "https://example.com", Niche.TECH);
        Offre second = new Offre(2L, "Offre 2", null, "https://example.com", Niche.TECH);
        first.ajouterTag(java);
        second.ajouterTag(java);

        // When
        offreRepository.saveAndFlush(first);
        offreRepository.saveAndFlush(second);

        // Then : 1 seul tag, 2 associations
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM offre_tags", Integer.class))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM offre_offres_tags", Integer.class))
                .isEqualTo(2);
    }
}
