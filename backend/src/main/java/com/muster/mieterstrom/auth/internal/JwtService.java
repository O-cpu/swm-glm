package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.api.AuthenticatedUser;
import com.muster.mieterstrom.auth.persistence.AppUserEntity;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class JwtService {

    private static final int MIN_RSA_KEY_BITS = 2048;

    private final AuthProperties.Jwt config;
    private final Clock clock;
    private final RSASSASigner signer;
    private final RSASSAVerifier verifier;

    public JwtService(AuthProperties authProperties, Clock clock) {
        this.config = authProperties.jwt();
        this.clock = clock;

        RSAPrivateKey privateKey = parsePrivateKey(config.privateKeyPem());
        RSAPublicKey publicKey = parsePublicKey(config.publicKeyPem());

        if (privateKey.getModulus().bitLength() < MIN_RSA_KEY_BITS
                || publicKey.getModulus().bitLength() < MIN_RSA_KEY_BITS) {
            throw new IllegalStateException("JWT RSA keys must be at least 2048 bits.");
        }

        this.signer = new RSASSASigner(privateKey);
        this.verifier = new RSASSAVerifier(publicKey);
    }

    public String issueAccessToken(AppUserEntity user) {
        return issueAccessToken(user.getId(), user.getRole());
    }

    public String issueAccessToken(UUID userId, String role) {
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(config.accessTokenTtlSeconds());
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(config.issuer())
                .audience(config.audience())
                .subject(userId.toString())
                .claim("role", role)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .build();

        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).build(), claims);
        try {
            jwt.sign(signer);
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to sign JWT", e);
        }
    }

    public Optional<AuthenticatedUser> verifyAccessToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            if (!jwt.verify(verifier)) {
                return Optional.empty();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (!config.issuer().equals(claims.getIssuer())) {
                return Optional.empty();
            }
            List<String> audience = claims.getAudience();
            if (audience == null || !audience.contains(config.audience())) {
                return Optional.empty();
            }

            Instant now = clock.instant();
            Date exp = claims.getExpirationTime();
            if (exp == null || exp.toInstant().isBefore(now.minusSeconds(config.clockSkewSeconds()))) {
                return Optional.empty();
            }
            Date nbf = claims.getNotBeforeTime();
            if (nbf != null && nbf.toInstant().isAfter(now.plusSeconds(config.clockSkewSeconds()))) {
                return Optional.empty();
            }

            String subject = claims.getSubject();
            String role = claims.getStringClaim("role");
            if (subject == null || role == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(UUID.fromString(subject), null, role));
        } catch (ParseException | JOSEException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static RSAPrivateKey parsePrivateKey(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalStateException(
                    "JWT_PRIVATE_KEY_PEM must be configured. Keys are never auto-generated at startup.");
        }
        try {
            byte[] der = decodePem(pem, "PRIVATE KEY");
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse JWT_PRIVATE_KEY_PEM (expected PKCS#8 PEM)", e);
        }
    }

    private static RSAPublicKey parsePublicKey(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalStateException(
                    "JWT_PUBLIC_KEY_PEM must be configured. Keys are never auto-generated at startup.");
        }
        try {
            byte[] der = decodePem(pem, "PUBLIC KEY");
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse JWT_PUBLIC_KEY_PEM (expected X.509 PEM)", e);
        }
    }

    private static byte[] decodePem(String rawPem, String label) {
        String normalized = rawPem.replace("\\n", "\n")
                .replace("-----BEGIN " + label + "-----", "")
                .replace("-----END " + label + "-----", "")
                .replaceAll("\\s+", "");
        return Base64.getDecoder().decode(normalized);
    }
}
