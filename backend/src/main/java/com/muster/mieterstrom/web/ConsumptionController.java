package com.muster.mieterstrom.web;

import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.DayConsumptionSummary;
import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.web.api.ConsumptionApi;
import com.muster.mieterstrom.web.dto.ConsumptionDayResponse;
import com.muster.mieterstrom.web.dto.ConsumptionMonthResponse;
import com.muster.mieterstrom.web.dto.ConsumptionYearsResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ConsumptionController implements ConsumptionApi {

    private final CatchUpCoordinator catchUpCoordinator;
    private final BillingQuery billingQuery;
    private final Clock clock;

    public ConsumptionController(CatchUpCoordinator catchUpCoordinator, BillingQuery billingQuery, Clock clock) {
        this.catchUpCoordinator = catchUpCoordinator;
        this.billingQuery = billingQuery;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<ConsumptionYearsResponse> listConsumptionYears() {
        catchUpCoordinator.ensureUpToDate();
        return ResponseEntity.ok(new ConsumptionYearsResponse(billingQuery.listYearConsumptions(clock).stream()
                .map(ApiDtoMapper::toYearAggregateItem)
                .toList()));
    }

    @Override
    public ResponseEntity<ConsumptionMonthResponse> getConsumptionMonth(String yearMonth) {
        YearMonth parsed;
        try {
            parsed = YearMonth.parse(yearMonth);
        } catch (DateTimeParseException ex) {
            throw ApiProblemException.badRequest("Invalid yearMonth: " + yearMonth);
        }

        catchUpCoordinator.ensureUpToDate();
        List<DayConsumptionSummary> days = billingQuery.aggregateDaysOfMonth(parsed, clock);
        if (days.isEmpty()) {
            throw ApiProblemException.notFound("No consumption data available for month " + yearMonth);
        }

        PeriodAggregate aggregate = billingQuery.aggregateMonth(parsed, clock);
        return ResponseEntity.ok(new ConsumptionMonthResponse(
                yearMonth,
                ApiDtoMapper.toPeriodAggregateResponse(aggregate),
                days.stream().map(ApiDtoMapper::toDayAggregateItem).toList()));
    }

    @Override
    public ResponseEntity<ConsumptionDayResponse> getConsumptionDay(LocalDate date) {
        catchUpCoordinator.ensureUpToDate();
        PeriodAggregate aggregate = billingQuery
                .aggregateDay(date, clock)
                .orElseThrow(() -> ApiProblemException.notFound("No consumption data available for date " + date));

        return ResponseEntity.ok(new ConsumptionDayResponse(date, ApiDtoMapper.toPeriodAggregateResponse(aggregate)));
    }
}
