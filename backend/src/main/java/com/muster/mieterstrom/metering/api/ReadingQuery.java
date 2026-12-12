package com.muster.mieterstrom.metering.api;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface ReadingQuery {

    LocalDate availableThrough(Clock clock);

    Optional<DailyReadingRecord> findDay(LocalDate date, Clock clock);

    List<DailyReadingRecord> findRange(LocalDate startInclusive, LocalDate endInclusive, Clock clock);

    List<DailyReadingRecord> findMonth(YearMonth yearMonth, Clock clock);

    Optional<DailyReadingRecord> findLatest(Clock clock);

    BigDecimal meterReadingAtStartOf(LocalDate date);

    GenerationStateSnapshot generationState();
}
