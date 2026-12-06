package com.affiliatelink.profile;

import java.util.Optional;

/**
 * API publique du module profile pour l'authentification.
 * Utilisée par le module security ; implémentée en interne par ProfileAuthenticationService.
 */
public interface ProfileAuthenticationApi {

    /**
     * @return les données d'authentification, ou {@link Optional#empty()} si l'e-mail est inconnu.
     *         Ce n'est pas une erreur ici : c'est le module security qui décide de la réponse
     *         (401 générique, sans révéler que l'e-mail n'existe pas).
     */
    Optional<ProfileCredentials> findCredentialsByEmail(String email);
}
