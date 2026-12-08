package com.affiliatelink.security.web;

import com.affiliatelink.common.exception.security.InvalidAccessTokenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Point d'entrée appelé par l'ExceptionTranslationFilter quand une requête ANONYME
 * atteint une route protégée : réponse 401.
 *
 * <p>Les filtres s'exécutent AVANT le DispatcherServlet : un {@code @RestControllerAdvice}
 * ne voit pas leurs exceptions. On délègue donc au {@link HandlerExceptionResolver} de
 * Spring MVC, qui appelle GlobalExceptionHandler : les erreurs de sécurité ont ainsi
 * exactement le même format ProblemDetail que le reste de l'API.</p>
 */
public class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final HandlerExceptionResolver handlerExceptionResolver;

    public ProblemDetailAuthenticationEntryPoint(HandlerExceptionResolver handlerExceptionResolver) {
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) {
        AuthenticationException cause = authException;
        String challenge = "Bearer";

        // Un token a été envoyé mais refusé par le filtre JWT : on le dit au client (RFC 6750 §3.1).
        if (Boolean.TRUE.equals(request.getAttribute(JwtAuthenticationFilter.INVALID_TOKEN_ATTRIBUTE))) {
            cause = new InvalidAccessTokenException();
            challenge = "Bearer error=\"invalid_token\"";
        }

        // Un 401 doit indiquer comment s'authentifier (RFC 9110 §11.6.1).
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        if (handlerExceptionResolver.resolveException(request, response, null, cause) == null) {
            // Filet de sécurité : aucun handler n'a écrit la réponse -> 401 brut plutôt qu'un 200 vide.
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        }
    }
}
