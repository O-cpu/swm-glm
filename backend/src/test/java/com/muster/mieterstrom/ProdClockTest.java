package com.muster.mieterstrom;

import static org.assertj.core.api.Assertions.assertThat;

import com.muster.mieterstrom.shared.BerlinClockConfig;
import com.muster.mieterstrom.shared.E2eClockConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProdClockTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(BerlinClockConfig.class, E2eClockConfig.class);

    @Test
    void prodProfileDoesNotRegisterE2eClockAndIgnoresDemoClockProperty() {
        contextRunner
                .withPropertyValues("spring.profiles.active=prod", "demo.clock=2026-12-11T10:15:00+01:00")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(E2eClockConfig.class);
                    assertThat(context).hasBean("berlinClock");

                    Clock clock = context.getBean(Clock.class);
                    assertThat(clock.getZone()).isEqualTo(BerlinClockConfig.BERLIN_ZONE);
                    assertThat(clock.instant())
                            .isNotEqualTo(OffsetDateTime.parse("2026-12-11T10:15:00+01:00")
                                    .toInstant());
                    assertThat(Math.abs(clock.instant().getEpochSecond()
                                    - Instant.now().getEpochSecond()))
                            .isLessThan(10L);
                });
    }

    @Test
    void e2eProfileUsesFixedClockFromDemoClockProperty() {
        contextRunner
                .withPropertyValues("spring.profiles.active=e2e", "demo.clock=2026-12-11T10:15:00+01:00")
                .run(context -> {
                    assertThat(context).hasSingleBean(E2eClockConfig.class);
                    assertThat(context).doesNotHaveBean(BerlinClockConfig.class);

                    Clock clock = context.getBean(Clock.class);
                    assertThat(clock.getZone()).isEqualTo(BerlinClockConfig.BERLIN_ZONE);
                    assertThat(clock.instant())
                            .isEqualTo(OffsetDateTime.parse("2026-12-11T10:15:00+01:00")
                                    .toInstant());
                });
    }
}
