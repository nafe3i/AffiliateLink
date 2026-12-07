package com.affiliatelink.security.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Appelé par l'ExceptionTranslationFilter quand une requête AUTHENTIFIÉE est refusée par
 * une règle d'accès (ex. rôle insuffisant) : réponse 403.
 * Même délégation que {@link ProblemDetailAuthenticationEntryPoint} : format ProblemDetail unique.
 */
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    private final HandlerExceptionResolver handlerExceptionResolver;

    public ProblemDetailAccessDeniedHandler(HandlerExceptionResolver handlerExceptionResolver) {
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) {
        if (handlerExceptionResolver.resolveException(request, response, null, accessDeniedException) == null) {
            // Filet de sécurité : aucun handler n'a écrit la réponse -> 403 brut plutôt qu'un 200 vide.
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        }
    }
}
