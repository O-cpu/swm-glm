package com.muster.mieterstrom.metering.api;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public interface ReadingCatchUp {

    ReadingCatchUpResult catchUpReadings(Clock clock);

    void recordGenerationState(@Nullable LocalDate lastReadingDate, Instant runAt);

    GenerationStateSnapshot currentState();
}
