package com.affiliatelink.profile;

/**
 * Vue immuable d'un profil pour l'authentification (DTO inter-modules).
 * On n'expose jamais l'entité JPA {@code Profile} hors du module.
 *
 * @param id           identifiant du profil (futur claim "sub" du JWT)
 * @param email        identifiant de connexion
 * @param passwordHash hash BCrypt, jamais le mot de passe en clair
 * @param role         rôle déduit du type de profil
 * @param active       true seulement si le statut est ACTIVE
 */
public record ProfileCredentials(
        Long id,
        String email,
        String passwordHash,
        ProfileRole role,
        boolean active
) {
}
