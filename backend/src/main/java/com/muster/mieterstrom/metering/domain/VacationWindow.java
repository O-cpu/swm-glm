package com.muster.mieterstrom.metering.domain;

import java.time.LocalDate;

public record VacationWindow(LocalDate startInclusive, LocalDate endExclusive) {

    public boolean contains(LocalDate date) {
        return !date.isBefore(startInclusive) && date.isBefore(endExclusive);
    }
}
