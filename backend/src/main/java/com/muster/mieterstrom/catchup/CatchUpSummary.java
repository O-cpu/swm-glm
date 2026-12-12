package com.muster.mieterstrom.catchup;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record CatchUpSummary(
        @Nullable LocalDate fromDate,
        @Nullable LocalDate toDate,
        int rowsInserted,
        int invoicesInserted,
        LocalDate availableThrough) {}
