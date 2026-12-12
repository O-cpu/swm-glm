package com.muster.mieterstrom.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.muster.mieterstrom.TestJwtKeys;
import com.muster.mieterstrom.auth.domain.InMemoryRateLimiter;
import com.muster.mieterstrom.auth.domain.PasswordPolicy;
import com.muster.mieterstrom.auth.domain.RefreshTokenCrypto;
import com.muster.mieterstrom.auth.internal.AuthProperties;
import com.muster.mieterstrom.auth.internal.JwtService;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthDomainTest {

    @Test
    void passwordPolicyValidatesLengthUnicodeLetterAndDigit() {
        assertThat(PasswordPolicy.isValid(null)).isFalse();
        assertThat(PasswordPolicy.isValid("short1a")).isFalse();
        assertThat(PasswordPolicy.isValid("abcdefgh")).isFalse();
        assertThat(PasswordPolicy.isValid("12345678")).isFalse();
        assertThat(PasswordPolicy.isValid("äöüß1234")).isTrue();
        assertThat(PasswordPolicy.isValid("another-pass1")).isTrue();
    }

    @Test
    void refreshTokenCryptoHashesAndComparesInConstantTime() {
        String tokenA = RefreshTokenCrypto.generateOpaqueToken();
        String tokenB = RefreshTokenCrypto.generateOpaqueToken();
        assertThat(tokenA).isNotEqualTo(tokenB).hasSize(43);

        String hashA = RefreshTokenCrypto.sha256Hex(tokenA);
        String hashB = RefreshTokenCrypto.sha256Hex(tokenB);
        assertThat(hashA).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(RefreshTokenCrypto.constantTimeEquals(hashA, hashA)).isTrue();
        assertThat(RefreshTokenCrypto.constantTimeEquals(hashA, hashB)).isFalse();
    }

    @Test
    void rateLimiterEnforcesWindowAndReturnsRetryAfter() {
        Instant start = Instant.parse("2026-12-11T09:15:00Z");
        InMemoryRateLimiter limiter = new InMemoryRateLimiter(Clock.fixed(start, ZoneOffset.UTC));
        Duration window = Duration.ofMinutes(15);

        assertThat(limiter.tryAcquire("k", 2, window).allowed()).isTrue();
        assertThat(limiter.tryAcquire("k", 2, window).allowed()).isTrue();

        InMemoryRateLimiter.Decision blocked = limiter.tryAcquire("k", 2, window);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isGreaterThan(0);
    }

    @Test
    void jwtServiceRefusesToStartWithoutConfiguredKeys() {
        AuthProperties missingKeys = new AuthProperties(
                new AuthProperties.Jwt("", "", "mieterstrom-portal", "mieterstrom-portal", 900, 1209600, 30),
                new AuthProperties.Cookie(false),
                new AuthProperties.RateLimit(10, 30, 900));

        assertThatThrownBy(() -> new JwtService(missingKeys, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY_PEM");
    }

    @Test
    void jwtServiceRejectsMalformedTokens() {
        AuthProperties props = new AuthProperties(
                new AuthProperties.Jwt(
                        TestJwtKeys.privatePem(),
                        TestJwtKeys.publicPem(),
                        "mieterstrom-portal",
                        "mieterstrom-portal",
                        900,
                        1209600,
                        30),
                new AuthProperties.Cookie(false),
                new AuthProperties.RateLimit(10, 30, 900));
        JwtService jwtService = new JwtService(props, Clock.systemUTC());

        assertThat(jwtService.verifyAccessToken("not-a-jwt")).isEmpty();
        assertThat(jwtService.verifyAccessToken("")).isEmpty();
    }

    @Test
    void jwtServiceAllows30SecondClockSkewAndRejectsBeyond() {
        Instant issuedAt = Instant.parse("2026-12-11T09:00:00Z");
        AuthProperties props = new AuthProperties(
                new AuthProperties.Jwt(
                        TestJwtKeys.privatePem(),
                        TestJwtKeys.publicPem(),
                        "mieterstrom-portal",
                        "mieterstrom-portal",
                        900,
                        1209600,
                        30),
                new AuthProperties.Cookie(false),
                new AuthProperties.RateLimit(10, 30, 900));

        JwtService issuer = new JwtService(props, Clock.fixed(issuedAt, ZoneOffset.UTC));
        String token = issuer.issueAccessToken(UUID.fromString("00000000-0000-4000-8000-000000000001"), "TENANT");

        // 25s past 900s exp -> accepted within 30s skew
        JwtService withinSkew = new JwtService(props, Clock.fixed(issuedAt.plusSeconds(925), ZoneOffset.UTC));
        assertThat(withinSkew.verifyAccessToken(token)).isPresent();

        // 35s past 900s exp -> rejected
        JwtService beyondSkew = new JwtService(props, Clock.fixed(issuedAt.plusSeconds(935), ZoneOffset.UTC));
        assertThat(beyondSkew.verifyAccessToken(token)).isEmpty();
    }

    @Test
    void jwtServiceRejectsRsaKeysShorterThan2048Bits() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(1024);
        KeyPair pair = generator.generateKeyPair();
        String privPem = TestJwtKeys.toPem("PRIVATE KEY", pair.getPrivate().getEncoded());
        String pubPem = TestJwtKeys.toPem("PUBLIC KEY", pair.getPublic().getEncoded());
        AuthProperties weakProps = new AuthProperties(
                new AuthProperties.Jwt(privPem, pubPem, "mieterstrom-portal", "mieterstrom-portal", 900, 1209600, 30),
                new AuthProperties.Cookie(false),
                new AuthProperties.RateLimit(10, 30, 900));

        assertThatThrownBy(() -> new JwtService(weakProps, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2048");
    }
}
