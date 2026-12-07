package com.affiliatelink.security.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Corps de POST /api/auth/refresh et POST /api/auth/logout.
 * Le refresh token voyage dans le corps (jamais dans l'URL : il finirait dans les logs d'accès).
 */
public record RefreshTokenRequestDTO(
        @NotBlank(message = "Refresh token is required")
        String refreshToken
) {
    // toString() d'un record affiche tous les champs : on masque le token.
    @Override
    public String toString() {
        return "RefreshTokenRequestDTO[refreshToken=***]";
    }
}
