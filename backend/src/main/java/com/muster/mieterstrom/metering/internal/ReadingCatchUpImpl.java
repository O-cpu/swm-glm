package com.muster.mieterstrom.metering.internal;

import com.muster.mieterstrom.metering.api.GenerationStateSnapshot;
import com.muster.mieterstrom.metering.api.ReadingCatchUp;
import com.muster.mieterstrom.metering.api.ReadingCatchUpResult;
import com.muster.mieterstrom.metering.domain.AvailabilityClock;
import com.muster.mieterstrom.metering.domain.DailyReadingGenerator;
import com.muster.mieterstrom.metering.domain.GeneratedDay;
import com.muster.mieterstrom.metering.domain.YearVacations;
import com.muster.mieterstrom.metering.persistence.DailyReadingEntity;
import com.muster.mieterstrom.metering.persistence.DailyReadingRepository;
import com.muster.mieterstrom.metering.persistence.GenerationStateEntity;
import com.muster.mieterstrom.metering.persistence.GenerationStateRepository;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ReadingCatchUpImpl implements ReadingCatchUp {

    private static final String INSERT_SQL = """
            INSERT INTO daily_reading (
                meter_id,
                reading_date,
                consumption_kwh,
                pv_kwh,
                grid_kwh,
                meter_reading_kwh
            ) VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (meter_id, reading_date) DO NOTHING
            """;

    private final DailyReadingRepository dailyReadingRepository;
    private final GenerationStateRepository generationStateRepository;
    private final JdbcTemplate jdbcTemplate;

    public ReadingCatchUpImpl(
            DailyReadingRepository dailyReadingRepository,
            GenerationStateRepository generationStateRepository,
            JdbcTemplate jdbcTemplate) {
        this.dailyReadingRepository = dailyReadingRepository;
        this.generationStateRepository = generationStateRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public ReadingCatchUpResult catchUpReadings(Clock clock) {
        LocalDate availableThrough = AvailabilityClock.availableThrough(clock);
        GenerationStateEntity state = loadSingletonState();
        LocalDate existingLastDate = state.getLastReadingDate();

        LocalDate fromDate = existingLastDate == null
                ? DailyReadingGenerator.HISTORY_START
                : maxDate(DailyReadingGenerator.HISTORY_START, existingLastDate.plusDays(1));

        if (fromDate.isAfter(availableThrough)) {
            return new ReadingCatchUpResult(null, null, 0, existingLastDate, availableThrough);
        }

        long runningMeterCts = resolveStartingMeterCts(fromDate);
        Map<Integer, YearVacations> vacationsByYear = new HashMap<>();
        List<RowToInsert> rows = new ArrayList<>();

        for (LocalDate date = fromDate; !date.isAfter(availableThrough); date = date.plusDays(1)) {
            YearVacations vacations =
                    vacationsByYear.computeIfAbsent(date.getYear(), DailyReadingGenerator::vacationsForYear);
            GeneratedDay generated = DailyReadingGenerator.generateDay(date, vacations);
            runningMeterCts += generated.consumptionCts();
            rows.add(new RowToInsert(
                    date,
                    generated.consumptionKwh(),
                    generated.pvKwh(),
                    generated.gridKwh(),
                    BigDecimal.valueOf(runningMeterCts, 2)));
        }

        int[] counts = jdbcTemplate.batchUpdate(INSERT_SQL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                RowToInsert row = rows.get(i);
                ps.setObject(1, MeteringConstants.DEMO_METER_ID);
                ps.setDate(2, Date.valueOf(row.date()));
                ps.setBigDecimal(3, row.consumptionKwh());
                ps.setBigDecimal(4, row.pvKwh());
                ps.setBigDecimal(5, row.gridKwh());
                ps.setBigDecimal(6, row.meterReadingKwh());
            }

            @Override
            public int getBatchSize() {
                return rows.size();
            }
        });

        int inserted = 0;
        for (int count : counts) {
            if (count > 0) {
                inserted += count;
            }
        }

        LocalDate newLastDate =
                existingLastDate == null ? availableThrough : maxDate(existingLastDate, availableThrough);
        return new ReadingCatchUpResult(fromDate, availableThrough, inserted, newLastDate, availableThrough);
    }

    @Override
    public void recordGenerationState(@Nullable LocalDate lastReadingDate, Instant runAt) {
        GenerationStateEntity state = loadSingletonState();
        state.setLastReadingDate(lastReadingDate);
        state.setLastRunAt(runAt);
        generationStateRepository.save(state);
    }

    @Override
    public GenerationStateSnapshot currentState() {
        GenerationStateEntity state = loadSingletonState();
        return new GenerationStateSnapshot(state.getLastReadingDate(), state.getLastRunAt());
    }

    private GenerationStateEntity loadSingletonState() {
        return generationStateRepository
                .findById(GenerationStateEntity.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Missing singleton generation_state row (id=1)."));
    }

    private long resolveStartingMeterCts(LocalDate fromDate) {
        if (!fromDate.isAfter(DailyReadingGenerator.HISTORY_START)) {
            return DailyReadingGenerator.INITIAL_METER_CTS;
        }
        LocalDate previousDate = fromDate.minusDays(1);
        return dailyReadingRepository
                .findByIdMeterIdAndIdReadingDate(MeteringConstants.DEMO_METER_ID, previousDate)
                .map(DailyReadingEntity::getMeterReadingKwh)
                .map(value -> value.movePointRight(2).longValueExact())
                .orElseGet(() -> recomputeMeterCtsThrough(previousDate));
    }

    private static long recomputeMeterCtsThrough(LocalDate throughDate) {
        long meterCts = DailyReadingGenerator.INITIAL_METER_CTS;
        Map<Integer, YearVacations> vacationsByYear = new HashMap<>();
        for (LocalDate d = DailyReadingGenerator.HISTORY_START; !d.isAfter(throughDate); d = d.plusDays(1)) {
            YearVacations vacations =
                    vacationsByYear.computeIfAbsent(d.getYear(), DailyReadingGenerator::vacationsForYear);
            meterCts += DailyReadingGenerator.generateDay(d, vacations).consumptionCts();
        }
        return meterCts;
    }

    private static LocalDate maxDate(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private record RowToInsert(
            LocalDate date,
            BigDecimal consumptionKwh,
            BigDecimal pvKwh,
            BigDecimal gridKwh,
            BigDecimal meterReadingKwh) {}
}
