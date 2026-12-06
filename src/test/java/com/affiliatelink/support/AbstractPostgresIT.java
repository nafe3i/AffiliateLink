package com.affiliatelink.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Classe parente de tous les tests qui ont besoin d'une vraie base PostgreSQL (*IT).
 *
 * <p>Elle regroupe deux responsabilités qui étaient répétées dans chaque classe de test :</p>
 * <ol>
 *   <li><b>La base</b> : un PostgreSQL 17 dans Docker (Testcontainers), branché sur Spring
 *       par {@link ServiceConnection}, qui remplace l'URL, l'utilisateur et le mot de passe
 *       de application.properties. Flyway applique ensuite les migrations, comme en production.</li>
 *   <li><b>L'isolation des tests</b> : la base est vidée avant chaque test
 *       ({@link DatabaseCleaner}), quel que soit l'ordre d'exécution.</li>
 * </ol>
 *
 * <p><b>Conteneur unique (singleton).</b> Le champ est {@code static} : il n'existe qu'une fois
 * pour toute la JVM de test. Le bloc {@code static} le démarre une seule fois, quand la première
 * classe fille est chargée. On n'utilise volontairement ni {@code @Testcontainers} ni
 * {@code @Container} : ils arrêteraient le conteneur à la fin de chaque classe, alors que les
 * contextes Spring mis en cache pointent encore vers lui. C'est Ryuk (Testcontainers) qui le
 * supprime à la fin du build.</p>
 *
 * <p><b>Choix de conception.</b> Une classe abstraite permet de partager aussi un champ injecté
 * ({@code jdbcTemplate}) et un {@code @BeforeEach}. Contrepartie : Java n'autorise qu'un seul
 * {@code extends}. Une classe de test qui hérite déjà d'une autre classe devra passer par une
 * hiérarchie (ex. {@code AbstractAuthenticatedIT extends AbstractPostgresIT}).</p>
 *
 * <p>Utilisation : {@code class MonTestIT extends AbstractPostgresIT { ... }}.</p>
 */
public abstract class AbstractPostgresIT {

    /** Le conteneur PostgreSQL partagé ; Spring Boot lit ce champ grâce à {@link ServiceConnection}. */
    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    static {
        // Bloquant : télécharge l'image si besoin, démarre le conteneur et attend que
        // PostgreSQL accepte les connexions. Exécuté une seule fois pour toute la JVM.
        POSTGRES.start();
    }

    /** Accès SQL direct, disponible dans les classes filles pour vérifier l'état de la base. */
    @Autowired
    protected JdbcTemplate jdbcTemplate;

    /**
     * Exécuté avant chaque test, et avant les {@code @BeforeEach} des classes filles
     * (JUnit exécute d'abord ceux de la classe parente) : les données préparées par une
     * classe fille sont donc insérées dans une base déjà vide.
     */
    @BeforeEach
    protected void resetDatabase() {
        DatabaseCleaner.clean(jdbcTemplate);
    }
}
