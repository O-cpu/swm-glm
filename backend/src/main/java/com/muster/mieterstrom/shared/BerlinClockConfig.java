package com.muster.mieterstrom.shared;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!e2e")
public class BerlinClockConfig {

    public static final ZoneId BERLIN_ZONE = ZoneId.of("Europe/Berlin");

    @Bean
    public Clock berlinClock() {
        return Clock.system(BERLIN_ZONE);
    }
}
