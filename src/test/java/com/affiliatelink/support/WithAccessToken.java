package com.affiliatelink.support;

import com.affiliatelink.profile.ProfileRole;
import org.springframework.security.test.context.support.WithSecurityContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exécute un test (ou toute une classe) avec l'identité que le filtre JWT aurait placée
 * dans le SecurityContext pour un access token valide : principal {@code AccessTokenClaims},
 * autorité {@code ROLE_<role>}.
 *
 * <p>Pour les tests de la couche web (@WebMvcTest) : on teste les contrôleurs et les règles
 * d'accès sans fabriquer de vrai token. Les vrais tokens sont testés de bout en bout
 * (SecurityIT, AffiliateLinkEndToEndIT).</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@WithSecurityContext(factory = WithAccessTokenSecurityContextFactory.class)
public @interface WithAccessToken {

    long profileId() default 1L;

    ProfileRole role();
}
