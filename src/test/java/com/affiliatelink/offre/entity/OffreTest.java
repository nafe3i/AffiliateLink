package com.affiliatelink.offre.entity;

import com.affiliatelink.common.domain.Niche;
import com.affiliatelink.common.exception.offre.OffreNotValideException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitaires de l'entité Offre : validations des champs
 * et gestion des tags (sans doublon, partagés entre offres).
 */
class OffreTest {

    private static Offre offre() {
        return new Offre(1L, "Offre", "Description", "https://example.com", Niche.TECH);
    }

    @ParameterizedTest(name = "advertiserId invalide = {0}")
    @ValueSource(longs = {0L, -1L})
    void shouldRejectNonPositiveAdvertiserId(long advertiserId) {
        assertThatThrownBy(() -> new Offre(advertiserId, "Offre", null, "https://example.com", Niche.TECH))
                .isInstanceOf(OffreNotValideException.class);
    }

    @ParameterizedTest(name = "titre invalide = [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void shouldRejectMissingTitle(String title) {
        assertThatThrownBy(() -> new Offre(1L, title, null, "https://example.com", Niche.TECH))
                .isInstanceOf(OffreNotValideException.class);
    }

    @Test
    void shouldRejectMissingLandingUrlAndNiche() {
        assertThatThrownBy(() -> new Offre(1L, "Offre", null, " ", Niche.TECH))
                .isInstanceOf(OffreNotValideException.class);
        assertThatThrownBy(() -> new Offre(1L, "Offre", null, "https://example.com", null))
                .isInstanceOf(OffreNotValideException.class);
    }

    @Test
    void shouldStripTitleAndLandingUrl() {
        // When
        Offre offre = new Offre(1L, "  Offre Java  ", null, "  https://example.com  ", Niche.TECH);

        // Then
        assertThat(offre.getTitle()).isEqualTo("Offre Java");
        assertThat(offre.getLandingUrl()).isEqualTo("https://example.com");
    }

    @Test
    @DisplayName("Un même tag (même nom normalisé) n'est enregistré qu'une fois sur l'offre")
    void shouldNotDuplicateTagsWithSameNormalizedName() {
        // Given
        Offre offre = offre();

        // When
        offre.ajouterTag(new Tag("JAVA"));
        offre.ajouterTag(new Tag(" java "));

        // Then
        assertThat(offre.getTags()).extracting(Tag::getName).containsExactly("java");
    }

    @Test
    @DisplayName("Un même objet Tag peut être partagé entre deux offres")
    void shouldShareSameTagBetweenOffers() {
        // Given
        Tag java = new Tag("java");
        Offre first = offre();
        Offre second = offre();

        // When
        first.ajouterTag(java);
        second.ajouterTag(java);

        // Then
        assertThat(first.getTags()).containsExactly(java);
        assertThat(second.getTags()).containsExactly(java);
    }

    @Test
    void shouldReplaceTagsByRemovingOldAndAddingNew() {
        // Given
        Offre offre = offre();
        offre.ajouterTag(new Tag("java"));
        offre.ajouterTag(new Tag("spring"));

        // When
        // NB : un HashSet (comme dans OffreService) ; avec Set.of(...), remplacerTags()
        // lève une NullPointerException car il appelle contains(null) (voir rapport d'audit).
        offre.remplacerTags(new HashSet<>(Set.of(new Tag("spring"), new Tag("docker"))));

        // Then
        assertThat(offre.getTags()).extracting(Tag::getName)
                .containsExactlyInAnyOrder("spring", "docker");
    }

    @Test
    void shouldRejectNullTags() {
        Offre offre = offre();
        assertThatThrownBy(() -> offre.ajouterTag(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> offre.remplacerTags(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exposedTagsShouldBeReadOnly() {
        Offre offre = offre();
        assertThatThrownBy(() -> offre.getTags().add(new Tag("java")))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
