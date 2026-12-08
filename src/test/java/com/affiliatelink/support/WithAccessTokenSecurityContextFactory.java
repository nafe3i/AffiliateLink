package com.affiliatelink.support;

import com.affiliatelink.security.AccessTokenClaims;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

import java.util.List;

/** Construit le SecurityContext d'un test annoté {@link WithAccessToken}, comme le ferait JwtAuthenticationFilter. */
public class WithAccessTokenSecurityContextFactory implements WithSecurityContextFactory<WithAccessToken> {

    @Override
    public SecurityContext createSecurityContext(WithAccessToken annotation) {
        AccessTokenClaims principal = new AccessTokenClaims(annotation.profileId(), annotation.role());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + annotation.role().name()))));
        return context;
    }
}
