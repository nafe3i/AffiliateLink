package com.affiliatelink;

import com.affiliatelink.support.PostgresContainer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Le contexte Spring complet démarre sur une base PostgreSQL Testcontainers :
 * migrations Flyway appliquées et mapping JPA validé (ddl-auto=validate).
 *
 * Renommé depuis AffiliateLinkApplicationTests : il démarre Spring et une base,
 * c'est donc un test d'intégration (*IT), exécuté par Failsafe.
 */
@SpringBootTest
@ActiveProfiles("test")
class AffiliateLinkApplicationIT implements PostgresContainer {

    @Test
    void contextLoads() {
    }
}
