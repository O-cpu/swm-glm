package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.api.AuthCookieSettings;
import com.muster.mieterstrom.auth.api.AuthService;
import com.muster.mieterstrom.auth.api.AuthTokens;
import com.muster.mieterstrom.auth.api.AuthenticatedUser;
import com.muster.mieterstrom.auth.api.ChangePasswordCommand;
import com.muster.mieterstrom.auth.domain.PasswordPolicy;
import com.muster.mieterstrom.auth.domain.RefreshTokenCrypto;
import com.muster.mieterstrom.auth.persistence.AppUserEntity;
import com.muster.mieterstrom.auth.persistence.AppUserRepository;
import com.muster.mieterstrom.auth.persistence.RefreshTokenEntity;
import com.muster.mieterstrom.auth.persistence.RefreshTokenRepository;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.shared.FieldViolation;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final AppUserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenTxService refreshTokenTxService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthProperties authProperties;
    private final Clock clock;
    private final String dummyHash;

    public AuthServiceImpl(
            AppUserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenTxService refreshTokenTxService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthProperties authProperties,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTxService = refreshTokenTxService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authProperties = authProperties;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-placeholder");
    }

    @Override
    @Transactional
    public AuthTokens login(String username, String password, String remoteAddress) {
        Optional<AppUserEntity> maybeUser = userRepository.findByUsername(username);
        if (maybeUser.isEmpty()) {
            passwordEncoder.matches(password, dummyHash);
            log.warn("Failed login attempt for username={} remoteAddress={}", sanitizeForLog(username), remoteAddress);
            throw ApiProblemException.invalidCredentials("Invalid username or password.");
        }

        AppUserEntity user = maybeUser.get();
        if (user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            log.warn("Failed login attempt for username={} remoteAddress={}", sanitizeForLog(username), remoteAddress);
            throw ApiProblemException.invalidCredentials("Invalid username or password.");
        }

        Instant now = clock.instant();
        long refreshTtlSeconds = authProperties.jwt().refreshTokenTtlSeconds();
        Instant expiresAt = now.plusSeconds(refreshTtlSeconds);
        String rawRefresh = RefreshTokenCrypto.generateOpaqueToken();
        String hash = RefreshTokenCrypto.sha256Hex(rawRefresh);
        UUID familyId = UUID.randomUUID();

        RefreshTokenEntity entity =
                new RefreshTokenEntity(UUID.randomUUID(), user.getId(), hash, familyId, expiresAt, now);
        refreshTokenRepository.save(entity);

        String accessToken = jwtService.issueAccessToken(user);
        return new AuthTokens(accessToken, authProperties.jwt().accessTokenTtlSeconds(), rawRefresh, refreshTtlSeconds);
    }

    @Override
    @Transactional
    public AuthTokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiProblemException.unauthenticated("Missing refresh token.");
        }

        String presentedHash = RefreshTokenCrypto.sha256Hex(rawRefreshToken);
        RefreshTokenEntity existing = refreshTokenRepository
                .findByTokenHash(presentedHash)
                .orElseThrow(() -> ApiProblemException.unauthenticated("Invalid refresh token."));

        if (!RefreshTokenCrypto.constantTimeEquals(existing.getTokenHash(), presentedHash)) {
            throw ApiProblemException.unauthenticated("Invalid refresh token.");
        }

        Instant now = clock.instant();
        if (existing.getRevokedAt() != null) {
            log.warn("Refresh token reuse detected for familyId={}, revoking family", existing.getFamilyId());
            refreshTokenTxService.revokeFamily(existing.getFamilyId(), now);
            throw ApiProblemException.unauthenticated("Refresh token has already been used.");
        }

        if (!existing.getExpiresAt().isAfter(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw ApiProblemException.unauthenticated("Refresh token has expired.");
        }

        AppUserEntity user = userRepository
                .findById(existing.getUserId())
                .orElseThrow(() -> ApiProblemException.unauthenticated("Account not found."));

        // Absolute family lifetime: new token inherits existing.getExpiresAt(), no sliding extension.
        String nextRaw = RefreshTokenCrypto.generateOpaqueToken();
        String nextHash = RefreshTokenCrypto.sha256Hex(nextRaw);
        UUID nextId = UUID.randomUUID();

        RefreshTokenEntity replacement = new RefreshTokenEntity(
                nextId, user.getId(), nextHash, existing.getFamilyId(), existing.getExpiresAt(), now);
        refreshTokenRepository.save(replacement);

        existing.setRevokedAt(now);
        existing.setReplacedBy(nextId);
        refreshTokenRepository.save(existing);

        String accessToken = jwtService.issueAccessToken(user);
        long remainingSeconds =
                Math.max(0L, Duration.between(now, existing.getExpiresAt()).getSeconds());
        return new AuthTokens(accessToken, authProperties.jwt().accessTokenTtlSeconds(), nextRaw, remainingSeconds);
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = RefreshTokenCrypto.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(entity -> {
            if (RefreshTokenCrypto.constantTimeEquals(entity.getTokenHash(), hash) && entity.getRevokedAt() == null) {
                entity.setRevokedAt(clock.instant());
                refreshTokenRepository.save(entity);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public void changePassword(AuthenticatedUser principal, ChangePasswordCommand command) {
        String current = command.currentPassword();
        String next = command.newPassword();
        String confirm = command.confirmPassword();

        // Exact evaluation order mandated by Section 11.3:
        // 1. confirmPassword differs from newPassword -> 422 password.mismatch
        if (!Objects.equals(next, confirm)) {
            throw ApiProblemException.validation(List.of(new FieldViolation("confirmPassword", "password.mismatch")));
        }
        // 2. newPassword shorter than 8 chars, or no Unicode letter, or no digit -> 422 password.policy
        if (!PasswordPolicy.isValid(next)) {
            throw ApiProblemException.validation(List.of(new FieldViolation("newPassword", "password.policy")));
        }
        // 3. newPassword equals currentPassword -> 422 password.unchanged
        if (Objects.equals(next, current)) {
            throw ApiProblemException.validation(List.of(new FieldViolation("newPassword", "password.unchanged")));
        }
        // 4. currentPassword does not match stored hash -> 401 INVALID_CREDENTIALS password.wrong
        AppUserEntity user = userRepository
                .findById(principal.userId())
                .orElseThrow(() -> ApiProblemException.unauthenticated("Account not found."));
        if (current == null
                || user.getPasswordHash() == null
                || !passwordEncoder.matches(current, user.getPasswordHash())) {
            throw ApiProblemException.invalidCredentials(
                    "Current password is incorrect.", List.of(new FieldViolation("currentPassword", "password.wrong")));
        }
        // 5. Otherwise -> 403 DEMO_READ_ONLY, stored hash remains unchanged.
        throw ApiProblemException.demoReadOnly();
    }

    @Override
    @Transactional(readOnly = true)
    public AuthenticatedUser getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser principal)) {
            throw ApiProblemException.unauthenticated("Authentication required.");
        }
        AppUserEntity user = userRepository
                .findById(principal.userId())
                .orElseThrow(() -> ApiProblemException.unauthenticated("Account not found."));
        return new AuthenticatedUser(user.getId(), user.getUsername(), user.getRole());
    }

    @Override
    public AuthCookieSettings cookieSettings() {
        return new AuthCookieSettings(
                authProperties.cookie().secure(), authProperties.jwt().refreshTokenTtlSeconds());
    }

    private static String sanitizeForLog(String value) {
        if (value == null) {
            return "<null>";
        }
        return value.replace('\r', '_').replace('\n', '_');
    }
}
