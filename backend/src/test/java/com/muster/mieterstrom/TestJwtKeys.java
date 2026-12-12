package com.muster.mieterstrom;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public final class TestJwtKeys {

    private static final String PRIVATE_PEM;
    private static final String PUBLIC_PEM;

    static {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            PRIVATE_PEM = toPem("PRIVATE KEY", pair.getPrivate().getEncoded());
            PUBLIC_PEM = toPem("PUBLIC KEY", pair.getPublic().getEncoded());
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate test RSA key pair", e);
        }
    }

    private TestJwtKeys() {}

    public static String privatePem() {
        return PRIVATE_PEM;
    }

    public static String publicPem() {
        return PUBLIC_PEM;
    }

    public static String toPem(String type, byte[] der) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        return "-----BEGIN " + type + "-----\n" + base64 + "\n-----END " + type + "-----";
    }

    public static class Initializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            TestPropertyValues.of(
                            "auth.jwt.private-key-pem=" + PRIVATE_PEM.replace("\n", "\\n"),
                            "auth.jwt.public-key-pem=" + PUBLIC_PEM.replace("\n", "\\n"))
                    .applyTo(context.getEnvironment());
        }
    }
}
