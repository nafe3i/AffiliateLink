package com.affiliatelink.security.service;

import java.time.Duration;
import java.util.UUID;

/**
 * Cycle de vie des refresh tokens : émission, rotation, révocation.
 *
 * <p>Implémentation : {@link com.affiliatelink.security.service.impl.RefreshTokenServiceImpl}.</p>
 */
public interface RefreshTokenService {

    /**
     * Ouvre une nouvelle session (nouvelle famille) : appelé au login.
     *
     * @return la valeur en clair, à envoyer au client ; elle n'est conservée nulle part côté serveur
     */
    String issue(Long profileId);

    /** Émet le token suivant d'une session existante (rotation). */
    String issue(Long profileId, UUID familyId);

    /**
     * Consomme un refresh token : le valide puis le révoque (il ne pourra plus servir).
     * Une réutilisation révoque toute la famille (détection de vol).
     *
     * @return le profil et la famille, pour émettre le token suivant de la même session
     * @throws com.affiliatelink.common.exception.security.InvalidRefreshTokenException token absent,
     *         inconnu, expiré, révoqué ou déjà utilisé
     */
    ConsumedRefreshToken consume(String rawToken);

    /** Déconnexion : révoque la session de ce token ; silencieux si le token est inconnu. */
    void revokeSessionOf(String rawToken);

    /** Révoque toute une session (compte devenu inactif). */
    void revokeFamily(UUID familyId);

    Duration refreshTokenTtl();

    /** Résultat d'une consommation réussie. */
    record ConsumedRefreshToken(Long profileId, UUID familyId) {
    }
}
