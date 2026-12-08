package com.affiliatelink.common.exception.security;

/**
 * Refresh token inconnu, expiré, révoqué ou déjà utilisé.
 * Une seule exception (et une seule réponse 401) pour tous ces cas : le client n'a pas
 * à savoir pourquoi, il doit simplement se reconnecter.
 */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Invalid refresh token");
    }
}
