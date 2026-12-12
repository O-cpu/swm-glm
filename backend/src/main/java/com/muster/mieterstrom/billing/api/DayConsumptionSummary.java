package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import java.time.LocalDate;

public record DayConsumptionSummary(LocalDate date, PeriodAggregate aggregate) {}
