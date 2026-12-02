package com.affiliatelink.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base PostgreSQL partagée par tous les tests qui démarrent Spring ou une base (*IT).
 *
 * <p>Une classe de test qui implémente cette interface obtient automatiquement
 * une vraie base PostgreSQL 17 dans Docker : {@link ServiceConnection} remplace
 * l'URL, l'utilisateur et le mot de passe de application.properties.
 * Flyway applique ensuite les migrations V1..V4, comme en production.</p>
 *
 * <p>Le conteneur est démarré une seule fois pour toute la JVM de test
 * (singleton) puis arrêté par Testcontainers (Ryuk) à la fin du build :
 * les contextes Spring mis en cache le réutilisent, ce qui garde le build rapide.</p>
 *
 * <p>Seuls Java et Docker sont nécessaires : aucune base locale n'est utilisée.</p>
 */
public interface PostgresContainer {

    @ServiceConnection
    PostgreSQLContainer POSTGRES = Holder.start();

    final class Holder {

        private Holder() {
        }

        private static PostgreSQLContainer start() {
            PostgreSQLContainer container = new PostgreSQLContainer("postgres:17");
            container.start();
            return container;
        }
    }
}
