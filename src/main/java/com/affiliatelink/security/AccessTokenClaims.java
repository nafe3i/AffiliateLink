package com.affiliatelink.security;

import com.affiliatelink.profile.ProfileRole;

/**
 * Identité extraite d'un access token VÉRIFIÉ (signature, expiration, émetteur).
 *
 * <p>Sert aussi de <i>principal</i> Spring Security : le filtre JWT le place dans le
 * SecurityContext, et un contrôleur le récupère avec {@code @AuthenticationPrincipal}.</p>
 *
 * <p>Placé à la racine du module {@code security} : c'est son API publique (Spring Modulith),
 * utilisable par les autres modules. Le reste de l'application ne dépend donc pas de JJWT.</p>
 *
 * @param profileId identifiant du profil (claim "sub")
 * @param role      rôle du profil (claim "role")
 */
public record AccessTokenClaims(Long profileId, ProfileRole role) {
}
