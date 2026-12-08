package com.affiliatelink.security.web;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.AccessTokenClaims;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** La règle "admin ou soi-même", sans HTTP : on lui donne une identité et un {id}. */
class SelfOrAdminAuthorizationManagerTest {

    private final SelfOrAdminAuthorizationManager manager = new SelfOrAdminAuthorizationManager("id");

    private static Authentication user(long profileId, ProfileRole role) {
        return UsernamePasswordAuthenticationToken.authenticated(
                new AccessTokenClaims(profileId, role), null,
                AuthorityUtils.createAuthorityList("ROLE_" + role.name()));
    }

    private boolean granted(Authentication auth, String id) {
        Map<String, String> variables = id == null ? Map.of() : Map.of("id", id);
        RequestAuthorizationContext context = new RequestAuthorizationContext(new MockHttpServletRequest(), variables);
        return manager.authorize(() -> auth, context).isGranted();
    }

    @Test
    void adminShouldAccessAnyProfile() {
        assertThat(granted(user(1, ProfileRole.ADMIN), "42")).isTrue();
    }

    @Test
    void profileShouldAccessItsOwnFile() {
        assertThat(granted(user(42, ProfileRole.ADVERTISER), "42")).isTrue();
    }

    @Test
    void profileShouldNotAccessAnotherProfile() {
        assertThat(granted(user(42, ProfileRole.ADVERTISER), "43")).isFalse();
        assertThat(granted(user(42, ProfileRole.PUBLISHER), "042")).as("comparaison stricte").isFalse();
        assertThat(granted(user(42, ProfileRole.PUBLISHER), "abc")).isFalse();
        assertThat(granted(user(42, ProfileRole.PUBLISHER), null)).isFalse();
    }

    @Test
    void anonymousOrMissingAuthenticationShouldBeDenied() {
        Authentication anonymous = new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

        assertThat(granted(anonymous, "42")).isFalse();
        assertThat(granted(null, "42")).isFalse();
    }
}
