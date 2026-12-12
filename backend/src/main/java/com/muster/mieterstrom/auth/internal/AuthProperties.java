package com.muster.mieterstrom.auth.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth")
public record AuthProperties(Jwt jwt, Cookie cookie, RateLimit rateLimit) {

    public record Jwt(
            String privateKeyPem,
            String publicKeyPem,
            String issuer,
            String audience,
            int accessTokenTtlSeconds,
            long refreshTokenTtlSeconds,
            long clockSkewSeconds) {}

    public record Cookie(boolean secure) {}

    public record RateLimit(int authMaxRequests, int writeMaxRequests, long windowSeconds) {}
}
