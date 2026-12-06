package com.affiliatelink.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Corps de POST /api/auth/login.
 * Pas de @Size sur le mot de passe : au login on ne révèle pas la politique de mot de passe,
 * une valeur fausse donne simplement 401.
 */
public record LoginRequestDTO(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @NotBlank(message = "Password is required")
        String password
) {
    // toString() d'un record affiche tous les champs : on masque le mot de passe
    // au cas où l'objet serait un jour loggé.
    @Override
    public String toString() {
        return "LoginRequestDTO[email=***, password=***]";
    }
}
