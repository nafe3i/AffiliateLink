package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.RefreshTokenService;
import com.affiliatelink.common.exception.security.InvalidRefreshTokenException;
import com.affiliatelink.security.config.JwtProperties;
import com.affiliatelink.security.entity.RefreshToken;
import com.affiliatelink.security.repository.RefreshTokenRepository;
import com.affiliatelink.security.service.RefreshTokenService.ConsumedRefreshToken;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Émission, rotation et refus des refresh tokens, avec une horloge fixe :
 * on teste l'expiration sans attendre 7 jours.
 */
class RefreshTokenServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final Duration TTL = Duration.ofDays(7);

    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final RefreshTokenServiceImpl service = new RefreshTokenServiceImpl(
            repository,
            new JwtProperties("unused-here", Duration.ofMinutes(15), TTL),
            Clock.fixed(NOW, ZoneOffset.UTC));

    private RefreshToken stored(String raw, UUID family, Instant expiresAt) {
        return new RefreshToken(3L, RefreshTokenServiceImpl.hash(raw), family, NOW.minusSeconds(60), expiresAt);
    }

    @Test
    void issueShouldStoreOnlyTheSha256HashWithSevenDaysTtl() {
        String raw = service.issue(3L);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(saved.capture());
        assertThat(raw).hasSize(43); // 32 octets en Base64URL sans "="
        assertThat(saved.getValue().getTokenHash())
                .hasSize(64)
                .isEqualTo(RefreshTokenServiceImpl.hash(raw))
                .isNotEqualTo(raw);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(TTL));
        assertThat(saved.getValue().getFamilyId()).isNotNull();
    }

    @Test
    void twoLoginsShouldOpenTwoDifferentFamilies() {
        service.issue(3L);
        service.issue(3L);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0).getFamilyId())
                .isNotEqualTo(saved.getAllValues().get(1).getFamilyId());
    }

    @Test
    void consumeShouldRevokeAValidTokenAndReturnItsSession() {
        UUID family = UUID.randomUUID();
        RefreshToken token = stored("raw", family, NOW.plus(TTL));
        when(repository.findForUpdateByTokenHash(RefreshTokenServiceImpl.hash("raw"))).thenReturn(Optional.of(token));

        ConsumedRefreshToken consumed = service.consume("raw");

        assertThat(consumed).isEqualTo(new ConsumedRefreshToken(3L, family));
        assertThat(token.getRevokedAt()).as("usage unique : révoqué dès qu'il sert").isEqualTo(NOW);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void consumeShouldRejectMissingToken(String raw) {
        assertThatThrownBy(() -> service.consume(raw)).isInstanceOf(InvalidRefreshTokenException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void consumeShouldRejectUnknownToken() {
        when(repository.findForUpdateByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.consume("forged")).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void consumeShouldRejectExpiredTokenWithoutRevokingTheFamily() {
        RefreshToken expired = stored("old", UUID.randomUUID(), NOW.minusSeconds(1));
        when(repository.findForUpdateByTokenHash(anyString())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.consume("old")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(repository, never()).revokeFamily(any(), any());
    }

    @Test
    void reusingAnAlreadyUsedTokenShouldRevokeTheWholeFamily() {
        UUID family = UUID.randomUUID();
        RefreshToken used = stored("stolen", family, NOW.plus(TTL));
        used.revoke(NOW.minusSeconds(30)); // déjà consommé par une rotation précédente
        when(repository.findForUpdateByTokenHash(anyString())).thenReturn(Optional.of(used));

        assertThatThrownBy(() -> service.consume("stolen")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(repository).revokeFamily(family, NOW);
    }

    @Test
    void revokeSessionOfShouldRevokeTheTokensFamily() {
        UUID family = UUID.randomUUID();
        when(repository.findByTokenHash(RefreshTokenServiceImpl.hash("raw")))
                .thenReturn(Optional.of(stored("raw", family, NOW.plus(TTL))));

        service.revokeSessionOf("raw");

        verify(repository).revokeFamily(family, NOW);
    }

    @Test
    void revokeSessionOfShouldSilentlyIgnoreUnknownOrMissingToken() {
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        service.revokeSessionOf("unknown");
        service.revokeSessionOf(null);

        verify(repository, never()).revokeFamily(any(), any());
    }
}
