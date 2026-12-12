package com.muster.mieterstrom.metering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.muster.mieterstrom.PostgresTestContainerConfiguration;
import com.muster.mieterstrom.TestJwtKeys;
import com.muster.mieterstrom.billing.api.InvoiceCatchUp;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.catchup.CatchUpReadinessHealthIndicator;
import com.muster.mieterstrom.catchup.CatchUpSummary;
import com.muster.mieterstrom.metering.api.DailyReadingRecord;
import com.muster.mieterstrom.metering.api.ReadingCatchUp;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.metering.domain.AvailabilityClock;
import com.muster.mieterstrom.metering.domain.DailyReadingGenerator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class CatchUpIntegrationTest {

    @Autowired
    private CatchUpCoordinator catchUpCoordinator;

    @Autowired
    private ReadingQuery readingQuery;

    @Autowired
    private ReadingCatchUp readingCatchUp;

    @Autowired
    private InvoiceCatchUp invoiceCatchUp;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void readinessEndpointReportsUpAfterStartupCatchUpAndDownBeforeCompletion() throws Exception {
        assertThat(catchUpCoordinator.hasCompletedOnce()).isTrue();

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // Verify a fresh coordinator before any run reports DOWN
        CatchUpCoordinator freshCoordinator = new CatchUpCoordinator(
                readingCatchUp,
                readingQuery,
                invoiceCatchUp,
                jdbcTemplate,
                transactionManager,
                fixedClock("2026-12-11T10:15:00+01:00"));
        CatchUpReadinessHealthIndicator freshIndicator = new CatchUpReadinessHealthIndicator(freshCoordinator);
        assertThat(freshIndicator.health().getStatus()).isEqualTo(Status.DOWN);
    }

    @Test
    void generatingThroughJuneThenDecemberDoesNotChangeJanuaryFirst() {
        resetMeteringTables();

        Clock endOfJuneClock = fixedClock("2025-07-01T10:00:00+02:00");
        CatchUpSummary juneSummary = catchUpCoordinator.catchUp(endOfJuneClock);
        assertThat(juneSummary.rowsInserted()).isEqualTo(181);
        assertThat(juneSummary.toDate()).isEqualTo(LocalDate.of(2025, 6, 30));

        DailyReadingRecord jan1Before =
                readingQuery.findDay(LocalDate.of(2025, 1, 1), endOfJuneClock).orElseThrow();
        assertThat(jan1Before.consumptionKwh()).isEqualByComparingTo("9.77");
        assertThat(jan1Before.pvKwh()).isEqualByComparingTo("0.72");
        assertThat(jan1Before.gridKwh()).isEqualByComparingTo("9.05");
        assertThat(jan1Before.meterReadingKwh()).isEqualByComparingTo("10009.77");

        Clock endOfDecClock = fixedClock("2026-01-01T10:00:00+01:00");
        CatchUpSummary decSummary = catchUpCoordinator.catchUp(endOfDecClock);
        assertThat(decSummary.rowsInserted()).isEqualTo(184);
        assertThat(decSummary.fromDate()).isEqualTo(LocalDate.of(2025, 7, 1));
        assertThat(decSummary.toDate()).isEqualTo(LocalDate.of(2025, 12, 31));

        DailyReadingRecord jan1After =
                readingQuery.findDay(LocalDate.of(2025, 1, 1), endOfDecClock).orElseThrow();
        assertThat(jan1After).isEqualTo(jan1Before);

        DailyReadingRecord dec31 =
                readingQuery.findDay(LocalDate.of(2025, 12, 31), endOfDecClock).orElseThrow();
        assertThat(dec31.consumptionKwh()).isEqualByComparingTo("7.93");
        assertThat(dec31.pvKwh()).isEqualByComparingTo("0.84");
        assertThat(dec31.gridKwh()).isEqualByComparingTo("7.09");
    }

    @Test
    void advancingAcross0600BoundaryAddsOneMatchingDayAndQueryCapsAtAvailableThrough() {
        resetMeteringTables();

        Clock beforeCutoff = fixedClock("2026-12-11T05:59:00+01:00");
        Instant fullStart = Instant.now();
        CatchUpSummary first = catchUpCoordinator.catchUp(beforeCutoff);
        Duration fullDuration = Duration.between(fullStart, Instant.now());
        assertThat(fullDuration).isLessThan(Duration.ofSeconds(10));
        assertThat(first.toDate()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(readingQuery.findDay(LocalDate.of(2026, 12, 10), beforeCutoff))
                .isEmpty();

        Clock atCutoff = fixedClock("2026-12-11T06:00:00+01:00");
        Instant singleDayStart = Instant.now();
        CatchUpSummary second = catchUpCoordinator.catchUp(atCutoff);
        Duration singleDayDuration = Duration.between(singleDayStart, Instant.now());
        assertThat(singleDayDuration).isLessThan(Duration.ofSeconds(1));
        assertThat(second.rowsInserted()).isEqualTo(1);
        assertThat(second.fromDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(second.toDate()).isEqualTo(LocalDate.of(2026, 12, 10));

        DailyReadingRecord dec10 =
                readingQuery.findDay(LocalDate.of(2026, 12, 10), atCutoff).orElseThrow();
        assertThat(dec10.consumptionKwh()).isEqualByComparingTo("8.39");
        assertThat(dec10.pvKwh()).isEqualByComparingTo("0.61");
        assertThat(dec10.gridKwh()).isEqualByComparingTo("7.78");
        assertThat(dec10.meterReadingKwh()).isEqualByComparingTo("15048.24");

        // Even though 2026-12-10 is now stored, a query with a 05:59 clock must not return it
        assertThat(readingQuery.findDay(LocalDate.of(2026, 12, 10), beforeCutoff))
                .isEmpty();
        assertThat(readingQuery.findLatest(beforeCutoff).orElseThrow().date()).isEqualTo(LocalDate.of(2026, 12, 9));

        // Verify meter start of November 2026 and Jan 2025
        assertThat(readingQuery.meterReadingAtStartOf(LocalDate.of(2025, 1, 1)))
                .isEqualByComparingTo(DailyReadingGenerator.INITIAL_METER_KWH);
        assertThat(readingQuery.meterReadingAtStartOf(LocalDate.of(2026, 11, 1)))
                .isEqualByComparingTo("14711.28");
        List<DailyReadingRecord> nov2026 = readingQuery.findMonth(YearMonth.of(2026, 11), atCutoff);
        assertThat(nov2026).hasSize(30);
        assertThat(nov2026.getLast().meterReadingKwh()).isEqualByComparingTo("14962.58");
    }

    @Test
    void leapDay20280229IsGeneratedAndSatisfiesPvPlusGridEqualsConsumption() {
        resetMeteringTables();

        Clock afterLeapDay = fixedClock("2028-03-01T06:01:00+01:00");
        catchUpCoordinator.catchUp(afterLeapDay);

        DailyReadingRecord leapDay =
                readingQuery.findDay(LocalDate.of(2028, 2, 29), afterLeapDay).orElseThrow();
        assertThat(leapDay.consumptionKwh()).isGreaterThan(BigDecimal.ZERO);
        assertThat(leapDay.pvKwh().add(leapDay.gridKwh())).isEqualByComparingTo(leapDay.consumptionKwh());
    }

    @Test
    void concurrentCatchUpInsertsEachDayOnceAndSecondRunIsIdempotent() throws Exception {
        resetMeteringTables();

        Clock goldenClock = fixedClock("2026-12-11T10:15:00+01:00");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<CatchUpSummary> firstFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return catchUpCoordinator.catchUp(goldenClock);
            });
            Future<CatchUpSummary> secondFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return catchUpCoordinator.catchUp(goldenClock);
            });

            ready.await();
            start.countDown();

            CatchUpSummary s1 = firstFuture.get();
            CatchUpSummary s2 = secondFuture.get();

            // 2025 (365) + 2026 Jan..Nov (334) + Dec 1..10 (10) = 709 days
            assertThat(s1.rowsInserted() + s2.rowsInserted()).isEqualTo(709);
            assertThat(Math.min(s1.rowsInserted(), s2.rowsInserted())).isZero();
        }

        Integer totalRows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM daily_reading", Integer.class);
        assertThat(totalRows).isEqualTo(709);

        DailyReadingRecord latest = readingQuery.findLatest(goldenClock).orElseThrow();
        assertThat(latest.date()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(latest.meterReadingKwh()).isEqualByComparingTo("15048.24");

        // Running catchUp again inserts nothing
        CatchUpSummary rerun = catchUpCoordinator.catchUp(goldenClock);
        assertThat(rerun.rowsInserted()).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM daily_reading", Integer.class))
                .isEqualTo(709);
    }

    @Test
    void ensureUpToDateTriggersWhenBehindAndSkipsWhenCurrent() {
        resetMeteringTables();

        Clock goldenClock = fixedClock("2026-12-11T10:15:00+01:00");
        catchUpCoordinator.ensureUpToDate(goldenClock);
        assertThat(readingQuery.generationState().lastReadingDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        Instant firstRunAt = readingQuery.generationState().lastRunAt();
        assertThat(firstRunAt).isEqualTo(goldenClock.instant());

        // Calling again with a later time on the same day when already current skips catch-up
        Clock sameDayLater = fixedClock("2026-12-11T18:00:00+01:00");
        catchUpCoordinator.ensureUpToDate(sameDayLater);
        assertThat(readingQuery.generationState().lastRunAt()).isEqualTo(firstRunAt);

        // Next day after 06:00 triggers lazy catch-up and appends 2026-12-11
        Clock nextDayAfterCutoff = fixedClock("2026-12-12T06:05:00+01:00");
        catchUpCoordinator.ensureUpToDate(nextDayAfterCutoff);
        assertThat(readingQuery.generationState().lastReadingDate()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(readingQuery.generationState().lastRunAt()).isEqualTo(nextDayAfterCutoff.instant());
    }

    private void resetMeteringTables() {
        jdbcTemplate.update("DELETE FROM invoice_line");
        jdbcTemplate.update("DELETE FROM invoice");
        jdbcTemplate.update("DELETE FROM daily_reading");
        jdbcTemplate.update("UPDATE generation_state SET last_reading_date = NULL, last_run_at = NULL WHERE id = 1");
    }

    private static Clock fixedClock(String isoOffsetDateTime) {
        return Clock.fixed(OffsetDateTime.parse(isoOffsetDateTime).toInstant(), AvailabilityClock.BERLIN_ZONE);
    }
}
