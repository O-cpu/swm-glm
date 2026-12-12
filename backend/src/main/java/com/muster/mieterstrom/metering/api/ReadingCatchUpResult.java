package com.muster.mieterstrom.metering.api;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record ReadingCatchUpResult(
        @Nullable LocalDate fromDate,
        @Nullable LocalDate toDate,
        int rowsInserted,
        @Nullable LocalDate effectiveLastReadingDate,
        LocalDate availableThrough) {}
