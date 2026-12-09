package com.affiliatelink.common.exception;

/**
 * Une donnée fournie viole une règle métier (champ obligatoire, valeur hors limites) :
 * traduite en 400 Bad Request.
 */
public abstract class BusinessValidationException extends BusinessException {

    protected BusinessValidationException(String errorCode, String message) {
        super(errorCode, message);
    }
}
