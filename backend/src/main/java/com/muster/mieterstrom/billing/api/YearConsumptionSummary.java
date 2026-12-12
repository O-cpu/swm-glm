package com.muster.mieterstrom.billing.api;

import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import java.util.List;

public record YearConsumptionSummary(int year, PeriodAggregate aggregate, List<MonthConsumptionSummary> months) {}
