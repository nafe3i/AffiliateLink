package com.affiliatelink.offre.service.impl;

import com.affiliatelink.offre.entity.Offre;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;

/**
 * Contrôle de propriété (US7) : une offre, et donc ses campagnes, ne se gère que par son annonceur.
 *
 * <p>Ce contrôle est fait dans le service, sur la ressource chargée en base. La règle d'URL
 * (hasRole ADVERTISER) dit "un annonceur peut modifier une offre" ; seule la donnée dit "laquelle".
 * C'est la défense contre l'IDOR / BOLA (OWASP API1:2023).</p>
 *
 * <p>{@link AccessDeniedException} est traduite en 403 ACCESS_DENIED par GlobalExceptionHandler.</p>
 */
final class OwnershipGuard {

    private static final Logger log = LoggerFactory.getLogger(OwnershipGuard.class);

    private OwnershipGuard() {
    }

    static void verifierProprietaire(Offre offre, Long advertiserId) {
        if (!offre.appartientA(advertiserId)) {
            // Identifiants techniques seulement : aucune donnée personnelle dans les logs.
            log.warn("Ownership check failed offerId={} callerId={}", offre.getId(), advertiserId);
            throw new AccessDeniedException("Not the owner of this offer");
        }
    }
}
