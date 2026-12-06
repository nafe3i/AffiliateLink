package com.affiliatelink.security.dto;

/**
 * Réponse d'un login réussi (forme inspirée de la réponse token OAuth 2.0, RFC 6749 §5.1).
 *
 * @param accessToken  JWT à envoyer dans l'en-tête Authorization: Bearer ...
 * @param refreshToken valeur opaque, à n'envoyer qu'à /api/auth/refresh (US4)
 * @param tokenType    toujours "Bearer"
 * @param expiresIn    durée de vie de l'access token, en secondes
 */
public record LoginResponseDTO(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
}
