package com.affiliatelink.common.exception;

/**
 * Racine des erreurs métier de l'application.
 *
 * <p>Chaque sous-classe concrète porte un <b>code d'erreur stable</b> (ex. CAMPAGNE_NOT_FOUND),
 * renvoyé au client dans la propriété "error" du ProblemDetail. Le code HTTP, lui, n'est pas
 * ici : il dépend de la catégorie (introuvable, conflit, invalide) et c'est
 * {@link GlobalExceptionHandler} qui le choisit. Le domaine ne dépend donc pas de HTTP.</p>
 *
 * <p>Catégories :</p>
 * <ul>
 *     <li>{@link ResourceNotFoundException} : la ressource demandée n'existe pas (404) ;</li>
 *     <li>{@link BusinessConflictException} : l'état actuel des données interdit l'opération (409) ;</li>
 *     <li>{@link BusinessValidationException} : une donnée viole une règle métier (400).</li>
 * </ul>
 */
public abstract class BusinessException extends RuntimeException {

    private final String errorCode;

    protected BusinessException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
