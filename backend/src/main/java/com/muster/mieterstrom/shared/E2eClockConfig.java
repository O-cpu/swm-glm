package com.muster.mieterstrom.shared;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("e2e")
public class E2eClockConfig {

    @Bean
    public Clock e2eClock(@Value("${demo.clock}") String demoClock) {
        return Clock.fixed(OffsetDateTime.parse(demoClock).toInstant(), BerlinClockConfig.BERLIN_ZONE);
    }
}
