package com.affiliatelink.common.exception;

/**
 * La requête est correcte, mais l'état actuel des données l'interdit
 * (compte non actif, transition de statut impossible, doublon) : traduite en 409 Conflict.
 */
public abstract class BusinessConflictException extends BusinessException {

    protected BusinessConflictException(String errorCode, String message) {
        super(errorCode, message);
    }
}
