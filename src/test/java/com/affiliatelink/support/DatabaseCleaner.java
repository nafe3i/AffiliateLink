package com.affiliatelink.support;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Vide toutes les tables métier avant un test qui valide réellement ses transactions
 * (tests de bout en bout, tests de module avec événements asynchrones).
 *
 * <p>Garantit l'indépendance des tests : aucun test ne dépend des données
 * ou de l'ordre d'exécution d'un autre test.</p>
 */
public final class DatabaseCleaner {

    private DatabaseCleaner() {
    }

    public static void clean(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                    affiliate_clicks,
                    affiliate_participations,
                    offre_offres_tags,
                    offre_campagnes,
                    offre_tags,
                    offre_offres,
                    profile_publishers,
                    profile_admins,
                    profile_advertisers,
                    profile_profiles,
                    event_publication,
                    security_refresh_tokens
                RESTART IDENTITY CASCADE
                """);
    }
}
