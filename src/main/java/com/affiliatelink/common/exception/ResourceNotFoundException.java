package com.affiliatelink.common.exception;

/**
 * La ressource demandée n'existe pas : traduite en 404 Not Found.
 */
public abstract class ResourceNotFoundException extends BusinessException {

    protected ResourceNotFoundException(String errorCode, String message) {
        super(errorCode, message);
    }
}
