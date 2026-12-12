package com.muster.mieterstrom.metering.api;

import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record GenerationStateSnapshot(
        @Nullable LocalDate lastReadingDate, @Nullable Instant lastRunAt) {}
