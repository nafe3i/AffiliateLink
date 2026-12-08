package com.affiliatelink.security.web;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.function.Supplier;

/**
 * Règle d'URL "l'administrateur, ou le profil lui-même" : autorise {@code /api/advertisers/{id}}
 * si l'appelant est ADMIN ou si {@code {id}} est son propre identifiant.
 *
 * <p>Appelée par l'AuthorizationFilter, après le filtre JWT : le principal est alors nos
 * {@link AccessTokenClaims}. La variable {@code id} vient du motif déclaré dans SecurityConfig.</p>
 *
 * <p>Tout ce qui n'est pas explicitement accordé est refusé (anonyme, id absent ou non numérique).
 * Un anonyme refusé reçoit 401, un utilisateur connu 403 : c'est l'ExceptionTranslationFilter
 * qui fait la différence.</p>
 */
public final class SelfOrAdminAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private static final AuthorizationDecision GRANTED = new AuthorizationDecision(true);
    private static final AuthorizationDecision DENIED = new AuthorizationDecision(false);

    private final String idVariable;

    public SelfOrAdminAuthorizationManager(String idVariable) {
        this.idVariable = idVariable;
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        // Le Supplier évite de lire le SecurityContext si aucune règle n'en a besoin.
        Authentication auth = authentication.get();
        // Pattern matching : vrai seulement si le filtre JWT a authentifié la requête
        // (un anonyme a pour principal la chaîne "anonymousUser").
        if (auth == null || !(auth.getPrincipal() instanceof AccessTokenClaims claims)) {
            return DENIED;
        }
        if (claims.role() == ProfileRole.ADMIN) {
            return GRANTED;
        }
        // Comparaison de chaînes : pas de parsing, donc pas d'exception sur "abc" ; "007" est refusé.
        String requestedId = context.getVariables().get(idVariable);
        return String.valueOf(claims.profileId()).equals(requestedId) ? GRANTED : DENIED;
    }
}
