package com.muster.mieterstrom.metering.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class AvailabilityClock {

    public static final ZoneId BERLIN_ZONE = ZoneId.of("Europe/Berlin");
    public static final LocalTime AVAILABILITY_CUTOFF = LocalTime.of(6, 0);

    private AvailabilityClock() {}

    public static LocalDate availableThrough(Clock clock) {
        ZonedDateTime berlinNow = clock.instant().atZone(BERLIN_ZONE);
        LocalDate yesterday = berlinNow.toLocalDate().minusDays(1);
        return !berlinNow.toLocalTime().isBefore(AVAILABILITY_CUTOFF) ? yesterday : yesterday.minusDays(1);
    }

    public static LocalDate todayBerlin(Clock clock) {
        return clock.instant().atZone(BERLIN_ZONE).toLocalDate();
    }
}
