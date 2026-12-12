package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.persistence.AppUserEntity;
import com.muster.mieterstrom.auth.persistence.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DemoUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserInitializer.class);

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DemoUserProperties demoUserProperties;

    public DemoUserInitializer(
            AppUserRepository userRepository, PasswordEncoder passwordEncoder, DemoUserProperties demoUserProperties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoUserProperties = demoUserProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppUserEntity user = userRepository
                .findByUsername(demoUserProperties.username())
                .orElseThrow(() ->
                        new IllegalStateException("Seeded demo user not found: " + demoUserProperties.username()));
        if (user.getPasswordHash() == null) {
            user.setPasswordHash(passwordEncoder.encode(demoUserProperties.password()));
            userRepository.save(user);
            log.info("Initialized Argon2id password hash for user {}", user.getUsername());
        }
    }
}
