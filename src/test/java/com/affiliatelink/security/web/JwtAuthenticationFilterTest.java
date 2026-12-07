package com.affiliatelink.security.web;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import com.affiliatelink.security.service.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Le filtre JWT seul, sans Spring : il authentifie (ou non), mais laisse toujours passer
 * la requête ; la décision d'accès appartient à l'AuthorizationFilter.
 */
class JwtAuthenticationFilterTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/offres");
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestWithoutAuthorizationHeaderShouldStayAnonymousAndContinue() throws Exception {
        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).as("la chaîne continue").isNotNull();
        verifyNoInteractions(jwtService);
    }

    @Test
    void nonBearerSchemeShouldBeIgnored() throws Exception {
        request.addHeader("Authorization", "Basic dXNlcjpwYXNz");

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(jwtService);
    }

    @Test
    void validTokenShouldAuthenticateWithPrincipalAndRoleAuthority() throws Exception {
        request.addHeader("Authorization", "Bearer good-token");
        when(jwtService.parseAccessToken("good-token"))
                .thenReturn(new AccessTokenClaims(3L, ProfileRole.ADVERTISER));

        filter.doFilter(request, response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getPrincipal()).isEqualTo(new AccessTokenClaims(3L, ProfileRole.ADVERTISER));
        assertThat(authentication.getCredentials()).as("aucun secret conservé").isNull();
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADVERTISER");
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void bearerSchemeShouldBeCaseInsensitive() throws Exception {
        request.addHeader("Authorization", "bearer good-token");
        when(jwtService.parseAccessToken("good-token")).thenReturn(new AccessTokenClaims(1L, ProfileRole.ADMIN));

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    @Test
    void invalidTokenShouldLeaveRequestAnonymousMarkItAndContinue() throws Exception {
        request.addHeader("Authorization", "Bearer expired-token");
        when(jwtService.parseAccessToken(anyString())).thenThrow(new ExpiredJwtException(null, null, "expired"));

        filter.doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(request.getAttribute(JwtAuthenticationFilter.INVALID_TOKEN_ATTRIBUTE)).isEqualTo(Boolean.TRUE);
        assertThat(response.getStatus()).as("le filtre ne répond pas lui-même").isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }
}
