package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.security.service.RefreshTokenService;
import com.affiliatelink.common.exception.security.InvalidRefreshTokenException;
import com.affiliatelink.profile.ProfileAuthenticationApi;
import com.affiliatelink.profile.ProfileCredentials;
import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.dto.LoginRequestDTO;
import com.affiliatelink.security.dto.LoginResponseDTO;
import com.affiliatelink.security.service.RefreshTokenService.ConsumedRefreshToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Orchestration du login et du renouvellement, collaborateurs simulés. */
class AuthServiceImplTest {

    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final ProfileAuthenticationApi profiles = mock(ProfileAuthenticationApi.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final RefreshTokenService refreshTokens = mock(RefreshTokenService.class);
    private final AuthServiceImpl authService = new AuthServiceImpl(authenticationManager, profiles, jwtService, refreshTokens);

    private static final UUID FAMILY = UUID.randomUUID();

    private static ProfileCredentials credentials(boolean active) {
        return new ProfileCredentials(3L, "adv@example.com", "$2a$hash", ProfileRole.ADVERTISER, active);
    }

    @BeforeEach
    void tokens() {
        when(jwtService.generateAccessToken(anyLong(), any())).thenReturn("access-token");
        when(jwtService.accessTokenTtl()).thenReturn(Duration.ofMinutes(15));
    }

    @Test
    void loginShouldIssueBearerTokensForAuthenticatedProfile() {
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated("adv@example.com", null, List.of()));
        when(profiles.findCredentialsByEmail("adv@example.com")).thenReturn(Optional.of(credentials(true)));
        when(refreshTokens.issue(3L)).thenReturn("refresh-token");

        LoginResponseDTO response = authService.login(new LoginRequestDTO("adv@example.com", "secret"));

        assertThat(response).isEqualTo(new LoginResponseDTO("access-token", "refresh-token", "Bearer", 900));
        verify(jwtService).generateAccessToken(3L, ProfileRole.ADVERTISER);
    }

    @Test
    void loginShouldIssueNothingWhenAuthenticationFails() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequestDTO("adv@example.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verify(refreshTokens, never()).issue(anyLong());
    }

    @Test
    void refreshShouldRotateWithinTheSameSession() {
        when(refreshTokens.consume("old")).thenReturn(new ConsumedRefreshToken(3L, FAMILY));
        when(profiles.findCredentialsById(3L)).thenReturn(Optional.of(credentials(true)));
        when(refreshTokens.issue(3L, FAMILY)).thenReturn("new-refresh");

        LoginResponseDTO response = authService.refresh("old");

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    void refreshShouldRevokeSessionAndRefuseWhenAccountIsNoLongerActive() {
        when(refreshTokens.consume("old")).thenReturn(new ConsumedRefreshToken(3L, FAMILY));
        when(profiles.findCredentialsById(3L)).thenReturn(Optional.of(credentials(false)));

        assertThatThrownBy(() -> authService.refresh("old")).isInstanceOf(DisabledException.class);
        verify(refreshTokens).revokeFamily(FAMILY);
        verify(jwtService, never()).generateAccessToken(anyLong(), any());
    }

    @Test
    void refreshShouldRefuseWhenProfileNoLongerExists() {
        when(refreshTokens.consume("old")).thenReturn(new ConsumedRefreshToken(3L, FAMILY));
        when(profiles.findCredentialsById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh("old")).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void refreshShouldPropagateInvalidRefreshToken() {
        when(refreshTokens.consume("forged")).thenThrow(new InvalidRefreshTokenException());

        assertThatThrownBy(() -> authService.refresh("forged")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(jwtService, never()).generateAccessToken(anyLong(), any());
    }
}
