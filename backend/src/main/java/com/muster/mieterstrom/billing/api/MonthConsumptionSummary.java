package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import java.time.YearMonth;

public record MonthConsumptionSummary(YearMonth yearMonth, PeriodAggregate aggregate) {}
