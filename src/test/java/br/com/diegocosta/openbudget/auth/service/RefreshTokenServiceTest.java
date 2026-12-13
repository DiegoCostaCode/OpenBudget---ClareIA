package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.model.RefreshToken;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.RefreshTokenRepository;
import br.com.diegocosta.openbudget.common.exception.InvalidRefreshTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(refreshTokenRepository);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("diego@example.com");
    }

    @Test
    @DisplayName("issue stores only SHA-256 hash and applies default 12h TTL when rememberMe=false")
    void shouldIssueDefaultSessionRefreshToken() {
        RefreshTokenService.IssuedRefreshToken issued = service.issue(user, false);

        assertNotNull(issued.rawToken());
        assertFalse(issued.rememberMe());
        assertEquals(43200L, issued.ttlSeconds());

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());

        RefreshToken saved = captor.getValue();
        assertEquals(user, saved.getUser());
        assertFalse(saved.isRememberMe());
        assertNotNull(saved.getFamilyId());
        assertEquals(RefreshTokenService.sha256Hex(issued.rawToken()), saved.getTokenHash());
        assertNotEquals(issued.rawToken(), saved.getTokenHash());
    }

    @Test
    @DisplayName("issue applies 14-day TTL when rememberMe=true")
    void shouldIssueRememberMeRefreshToken() {
        RefreshTokenService.IssuedRefreshToken issued = service.issue(user, true);

        assertTrue(issued.rememberMe());
        assertEquals(1209600L, issued.ttlSeconds());
        verify(refreshTokenRepository).save(argThat(RefreshToken::isRememberMe));
    }

    @Test
    @DisplayName("rotate revokes previous token, links replacedByHash, and preserves familyId and rememberMe")
    void shouldRotateValidRefreshToken() {
        UUID familyId = UUID.randomUUID();
        String rawOld = "raw-valid-refresh-token";

        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setFamilyId(familyId);
        existing.setRememberMe(true);
        existing.setTokenHash(RefreshTokenService.sha256Hex(rawOld));
        existing.setExpiresAt(LocalDateTime.now().plusDays(10));

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash()))
                .thenReturn(Optional.of(existing));

        RefreshTokenService.RotatedSession rotated = service.rotate(rawOld);

        assertSame(user, rotated.user());
        assertTrue(rotated.refreshToken().rememberMe());
        assertNotEquals(rawOld, rotated.refreshToken().rawToken());
        assertNotNull(existing.getRevokedAt());
        assertEquals(
                RefreshTokenService.sha256Hex(rotated.refreshToken().rawToken()),
                existing.getReplacedByHash()
        );

        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("rotate revokes entire family on reuse of already-revoked refresh token")
    void shouldRevokeFamilyOnRefreshTokenReuse() {
        UUID familyId = UUID.randomUUID();
        String reusedRaw = "stolen-reused-token";

        RefreshToken revoked = new RefreshToken();
        revoked.setUser(user);
        revoked.setFamilyId(familyId);
        revoked.setTokenHash(RefreshTokenService.sha256Hex(reusedRaw));
        revoked.setExpiresAt(LocalDateTime.now().plusDays(5));
        revoked.setRevokedAt(LocalDateTime.now().minusMinutes(5));

        when(refreshTokenRepository.findByTokenHash(revoked.getTokenHash()))
                .thenReturn(Optional.of(revoked));

        assertThrows(InvalidRefreshTokenException.class, () -> service.rotate(reusedRaw));

        verify(refreshTokenRepository).revokeActiveByFamilyId(eq(familyId), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("rotate rejects expired refresh token and marks it revoked")
    void shouldRejectExpiredRefreshToken() {
        String expiredRaw = "expired-token";
        RefreshToken expired = new RefreshToken();
        expired.setUser(user);
        expired.setFamilyId(UUID.randomUUID());
        expired.setTokenHash(RefreshTokenService.sha256Hex(expiredRaw));
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(refreshTokenRepository.findByTokenHash(expired.getTokenHash()))
                .thenReturn(Optional.of(expired));

        assertThrows(InvalidRefreshTokenException.class, () -> service.rotate(expiredRaw));
        assertNotNull(expired.getRevokedAt());
        verify(refreshTokenRepository).save(expired);
    }

    @Test
    @DisplayName("rotate rejects missing or unknown refresh tokens")
    void shouldRejectMissingOrUnknownRefreshToken() {
        assertThrows(InvalidRefreshTokenException.class, () -> service.rotate(null));
        assertThrows(InvalidRefreshTokenException.class, () -> service.rotate("   "));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());
        assertThrows(InvalidRefreshTokenException.class, () -> service.rotate("unknown-token"));
    }

    @Test
    @DisplayName("revokeByRawToken revokes active family and is idempotent when token is missing")
    void shouldRevokeFamilyOnLogout() {
        UUID familyId = UUID.randomUUID();
        String raw = "logout-token";

        RefreshToken token = new RefreshToken();
        token.setFamilyId(familyId);
        token.setTokenHash(RefreshTokenService.sha256Hex(raw));

        when(refreshTokenRepository.findByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));

        service.revokeByRawToken(raw);
        verify(refreshTokenRepository).revokeActiveByFamilyId(eq(familyId), any(LocalDateTime.class));

        service.revokeByRawToken(null);
        service.revokeByRawToken("  ");
    }

    @Test
    @DisplayName("revokeAllForUser revokes all active refresh tokens for a user")
    void shouldRevokeAllTokensForUser() {
        service.revokeAllForUser(user.getId());
        verify(refreshTokenRepository).revokeActiveByUserId(eq(user.getId()), any(LocalDateTime.class));
    }
}
