package com.affiliatelink.offre.repository;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.offre.entity.Offre;
import com.affiliatelink.offre.entity.Tag;
import com.affiliatelink.offre.repository.specification.OffreSpecifications;
import com.affiliatelink.support.DatabaseCleaner;
import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Recherche d'offres sur une vraie base PostgreSQL : Specifications
 * (chaque critère seul, une combinaison, aucun critère), pagination et tri.
 *
 * Chaque test est exécuté dans une transaction annulée à la fin (@DataJpaTest) :
 * les données d'un test ne sont jamais visibles par un autre.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class OffreRepositoryIT implements PostgresContainer {

    @Autowired
    private OffreRepository offreRepository;
    @Autowired
    private TagRepository tagRepository;

    private Offre javaTech;      // advertiser 1, TECH, tags java + spring
    private Offre gamingConsole; // advertiser 1, GAMING, tag console
    private Offre javaBeauty;    // advertiser 2, BEAUTY, tag java

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @BeforeEach
    void givenThreeOffers() {
        // Base vide (dans la transaction du test, annulée à la fin) : les données
        // validées par d'autres *IT (bout en bout, modules) ne doivent pas fausser les résultats.
        DatabaseCleaner.clean(jdbcTemplate);
        Tag java = tagRepository.save(new Tag("java"));
        Tag spring = tagRepository.save(new Tag("spring"));
        Tag console = tagRepository.save(new Tag("console"));

        javaTech = offre(1L, "Formation Java Avancée", Niche.TECH, java, spring);
        gamingConsole = offre(1L, "Console de jeu", Niche.GAMING, console);
        javaBeauty = offre(2L, "Crème JAVA bio", Niche.BEAUTY, java);
        offreRepository.flush();
    }

    private Offre offre(Long advertiserId, String title, Niche niche, Tag... tags) {
        Offre offre = new Offre(advertiserId, title, null, "https://example.com", niche);
        for (Tag tag : tags) {
            offre.ajouterTag(tag);
        }
        return offreRepository.save(offre);
    }

    private List<Offre> search(Niche niche, Long advertiserId, String tag, String keyword) {
        return offreRepository.findAll(
                OffreSpecifications.filtrer(niche, advertiserId, tag, keyword),
                Sort.by("id"));
    }

    // ---------------- Chaque critère seul ----------------

    @Test
    void searchByNicheOnly() {
        assertThat(search(Niche.GAMING, null, null, null)).containsExactly(gamingConsole);
    }

    @Test
    void searchByAdvertiserOnly() {
        assertThat(search(null, 1L, null, null)).containsExactly(javaTech, gamingConsole);
    }

    @Test
    @DisplayName("Recherche par tag : insensible à la casse et aux espaces, sans doublon de résultat")
    void searchByTagOnly() {
        assertThat(search(null, null, "  JAVA ", null)).containsExactly(javaTech, javaBeauty);
    }

    @Test
    @DisplayName("Recherche par mot-clé : contenu dans le titre, insensible à la casse")
    void searchByKeywordOnly() {
        assertThat(search(null, null, null, "java")).containsExactly(javaTech, javaBeauty);
    }

    // ---------------- Combinaison et aucun critère ----------------

    @Test
    void searchWithCombinedCriteriaShouldApplyAllOfThem() {
        assertThat(search(Niche.TECH, 1L, "java", "formation")).containsExactly(javaTech);
        assertThat(search(Niche.BEAUTY, 1L, "java", null)).isEmpty();
    }

    @Test
    void searchWithoutCriteriaShouldReturnAllOffers() {
        assertThat(search(null, null, null, null))
                .containsExactly(javaTech, gamingConsole, javaBeauty);
    }

    @Test
    void blankTagAndKeywordShouldBeIgnored() {
        assertThat(search(null, null, " ", "  ")).hasSize(3);
    }

    // ---------------- Pagination et tri ----------------

    @Test
    void paginationShouldReturnRequestedSliceAndTotals() {
        // When : page 1 (la 2e) de taille 2, triée par titre croissant
        Page<Offre> page = offreRepository.findAll(
                OffreSpecifications.filtrer(null, null, null, null),
                PageRequest.of(1, 2, Sort.by("title")));

        // Then : titres triés = Console..., Crème..., Formation... -> page 1 = [Formation...]
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent()).containsExactly(javaTech);
    }

    @Test
    void sortByTitleDescending() {
        Page<Offre> page = offreRepository.findAll(
                OffreSpecifications.filtrer(null, null, null, null),
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "title")));

        assertThat(page.getContent()).extracting(Offre::getTitle)
                .containsExactly("Formation Java Avancée", "Crème JAVA bio", "Console de jeu");
    }

    @Test
    void paginationWithTagFilterShouldCountDistinctOffers() {
        // Le filtre par tag fait une jointure : le total doit compter les offres, pas les lignes jointes.
        Page<Offre> page = offreRepository.findAll(
                OffreSpecifications.filtrer(null, null, "java", null),
                PageRequest.of(0, 1, Sort.by("id")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).containsExactly(javaTech);
    }

    @Test
    void createdAtShouldBeFilledOnInsert() {
        assertThat(offreRepository.findById(javaTech.getId()))
                .get().extracting(Offre::getCreatedAt).isNotNull();
    }
}
