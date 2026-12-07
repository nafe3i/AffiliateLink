package com.affiliatelink.security.web;

import com.affiliatelink.security.AccessTokenClaims;
import com.affiliatelink.security.service.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Filtre d'authentification JWT : transforme l'en-tête {@code Authorization: Bearer <token>}
 * en identité Spring Security, une fois par requête.
 *
 * <p>Il AUTHENTIFIE mais n'AUTORISE pas : il ne refuse jamais lui-même une requête.
 * <ul>
 *   <li>pas de token : la requête continue sans identité (anonyme) ;</li>
 *   <li>token valide : un {@code Authentication} (principal = {@link AccessTokenClaims},
 *       autorité = {@code ROLE_<role>}) est placé dans le SecurityContext ;</li>
 *   <li>token invalide : aucune identité, et la requête est marquée pour que le point
 *       d'entrée réponde 401 INVALID_TOKEN si la route est protégée.</li>
 * </ul>
 * C'est ensuite l'AuthorizationFilter, plus loin dans la chaîne, qui décide (règles de
 * SecurityConfig) : une route publique reste accessible même avec un token expiré.</p>
 *
 * <p>Volontairement PAS un {@code @Component} : Spring Boot enregistrerait sinon ce filtre
 * une seconde fois dans le conteneur de servlets, hors de la chaîne Spring Security.
 * Il est créé dans SecurityConfig.</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Attribut de requête posé quand un token a été envoyé mais refusé. */
    public static final String INVALID_TOKEN_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".INVALID_TOKEN";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        // 1. Pas de "Bearer ..." : rien à faire ici, la requête reste anonyme.
        //    (le schéma est insensible à la casse : RFC 9110 §11.1)
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();

        try {
            // 2. Vérification complète (signature, exp, iss, claims) : JwtException sinon.
            AccessTokenClaims claims = jwtService.parseAccessToken(token);

            // 3. Identité authentifiée : principal + rôle, pas de mot de passe (credentials = null).
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                    claims, null, List.of(new SimpleGrantedAuthority("ROLE_" + claims.role().name())));

            // 4. Nouveau contexte (jamais modifier le contexte partagé existant).
            SecurityContext context = securityContextHolderStrategy.createEmptyContext();
            context.setAuthentication(authentication);
            securityContextHolderStrategy.setContext(context);
        } catch (JwtException ex) {
            securityContextHolderStrategy.clearContext();
            request.setAttribute(INVALID_TOKEN_ATTRIBUTE, Boolean.TRUE);
            // Le type d'erreur seulement : jamais le token (il serait réutilisable depuis les logs).
            log.debug("Access token rejected reason={}", ex.getClass().getSimpleName());
        }

        // 5. Toujours continuer : c'est l'AuthorizationFilter qui accepte ou refuse.
        chain.doFilter(request, response);
    }
}
