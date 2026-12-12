package com.muster.mieterstrom.catchup;

import com.muster.mieterstrom.billing.api.InvoiceCatchUp;
import com.muster.mieterstrom.metering.api.GenerationStateSnapshot;
import com.muster.mieterstrom.metering.api.ReadingCatchUp;
import com.muster.mieterstrom.metering.api.ReadingCatchUpResult;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.shared.BerlinClockConfig;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CatchUpCoordinator {

    public static final long ADVISORY_LOCK_KEY = 482001L;

    private static final Logger log = LoggerFactory.getLogger(CatchUpCoordinator.class);

    private final ReadingCatchUp readingCatchUp;
    private final ReadingQuery readingQuery;
    private final InvoiceCatchUp invoiceCatchUp;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final AtomicBoolean completedOnce = new AtomicBoolean(false);

    public CatchUpCoordinator(
            ReadingCatchUp readingCatchUp,
            ReadingQuery readingQuery,
            InvoiceCatchUp invoiceCatchUp,
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.readingCatchUp = readingCatchUp;
        this.readingQuery = readingQuery;
        this.invoiceCatchUp = invoiceCatchUp;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public CatchUpSummary catchUp(Clock targetClock) {
        CatchUpSummary summary = transactionTemplate.execute(status -> {
            jdbcTemplate.query("SELECT pg_advisory_xact_lock(?)", rs -> null, ADVISORY_LOCK_KEY);

            ReadingCatchUpResult readingResult = readingCatchUp.catchUpReadings(targetClock);
            int invoicesInserted = invoiceCatchUp.catchUpInvoices(targetClock);

            readingCatchUp.recordGenerationState(readingResult.effectiveLastReadingDate(), targetClock.instant());

            return new CatchUpSummary(
                    readingResult.fromDate(),
                    readingResult.toDate(),
                    readingResult.rowsInserted(),
                    invoicesInserted,
                    readingResult.availableThrough());
        });

        if (summary == null) {
            throw new IllegalStateException("Catch-up transaction returned null summary.");
        }

        completedOnce.set(true);
        log.info(
                "Generation run completed: from={}, to={}, rows={}, invoices={}",
                summary.fromDate(),
                summary.toDate(),
                summary.rowsInserted(),
                summary.invoicesInserted());
        return summary;
    }

    public void ensureUpToDate() {
        ensureUpToDate(clock);
    }

    public void ensureUpToDate(Clock targetClock) {
        GenerationStateSnapshot state = readingCatchUp.currentState();
        LocalDate availableThrough = readingQuery.availableThrough(targetClock);
        boolean readingsBehind =
                state.lastReadingDate() == null || state.lastReadingDate().isBefore(availableThrough);
        LocalDate todayBerlin =
                targetClock.instant().atZone(BerlinClockConfig.BERLIN_ZONE).toLocalDate();
        LocalDate lastRunDateBerlin = state.lastRunAt() == null
                ? null
                : state.lastRunAt().atZone(BerlinClockConfig.BERLIN_ZONE).toLocalDate();
        boolean newCalendarDay = lastRunDateBerlin == null || lastRunDateBerlin.isBefore(todayBerlin);

        if (readingsBehind || newCalendarDay) {
            catchUp(targetClock);
        }
    }

    @Scheduled(cron = "0 15 6 * * *", zone = "Europe/Berlin")
    public void scheduledCatchUp() {
        catchUp(clock);
    }

    public boolean hasCompletedOnce() {
        return completedOnce.get();
    }
}
