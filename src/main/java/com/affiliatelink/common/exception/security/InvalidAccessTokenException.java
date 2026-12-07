package com.affiliatelink.common.exception.security;

import org.springframework.security.core.AuthenticationException;

/**
 * Un access token a été envoyé, mais il est invalide (mal formé, falsifié, expiré...).
 * Distinct d'une requête SANS token : le client sait qu'il doit renouveler son token
 * (401 INVALID_TOKEN) plutôt que se connecter (401 AUTHENTICATION_REQUIRED).
 */
public class InvalidAccessTokenException extends AuthenticationException {

    public InvalidAccessTokenException() {
        super("Invalid access token");
    }
}
