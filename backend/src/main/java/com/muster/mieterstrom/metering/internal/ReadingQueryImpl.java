package com.muster.mieterstrom.metering.internal;

import com.muster.mieterstrom.metering.api.DailyReadingRecord;
import com.muster.mieterstrom.metering.api.GenerationStateSnapshot;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.metering.domain.AvailabilityClock;
import com.muster.mieterstrom.metering.domain.DailyReadingGenerator;
import com.muster.mieterstrom.metering.persistence.DailyReadingEntity;
import com.muster.mieterstrom.metering.persistence.DailyReadingRepository;
import com.muster.mieterstrom.metering.persistence.GenerationStateEntity;
import com.muster.mieterstrom.metering.persistence.GenerationStateRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReadingQueryImpl implements ReadingQuery {

    private final DailyReadingRepository dailyReadingRepository;
    private final GenerationStateRepository generationStateRepository;

    public ReadingQueryImpl(
            DailyReadingRepository dailyReadingRepository, GenerationStateRepository generationStateRepository) {
        this.dailyReadingRepository = dailyReadingRepository;
        this.generationStateRepository = generationStateRepository;
    }

    @Override
    public LocalDate availableThrough(Clock clock) {
        return AvailabilityClock.availableThrough(clock);
    }

    @Override
    public Optional<DailyReadingRecord> findDay(LocalDate date, Clock clock) {
        LocalDate availableThrough = AvailabilityClock.availableThrough(clock);
        if (date.isBefore(DailyReadingGenerator.HISTORY_START) || date.isAfter(availableThrough)) {
            return Optional.empty();
        }
        return dailyReadingRepository
                .findByIdMeterIdAndIdReadingDate(MeteringConstants.DEMO_METER_ID, date)
                .map(ReadingQueryImpl::toRecord);
    }

    @Override
    public List<DailyReadingRecord> findRange(LocalDate startInclusive, LocalDate endInclusive, Clock clock) {
        LocalDate availableThrough = AvailabilityClock.availableThrough(clock);
        LocalDate effectiveStart = startInclusive.isBefore(DailyReadingGenerator.HISTORY_START)
                ? DailyReadingGenerator.HISTORY_START
                : startInclusive;
        LocalDate effectiveEnd = endInclusive.isAfter(availableThrough) ? availableThrough : endInclusive;
        if (effectiveStart.isAfter(effectiveEnd)) {
            return List.of();
        }
        return dailyReadingRepository
                .findByIdMeterIdAndIdReadingDateBetweenOrderByIdReadingDateAsc(
                        MeteringConstants.DEMO_METER_ID, effectiveStart, effectiveEnd)
                .stream()
                .map(ReadingQueryImpl::toRecord)
                .toList();
    }

    @Override
    public List<DailyReadingRecord> findMonth(YearMonth yearMonth, Clock clock) {
        return findRange(yearMonth.atDay(1), yearMonth.atEndOfMonth(), clock);
    }

    @Override
    public Optional<DailyReadingRecord> findLatest(Clock clock) {
        LocalDate availableThrough = AvailabilityClock.availableThrough(clock);
        if (availableThrough.isBefore(DailyReadingGenerator.HISTORY_START)) {
            return Optional.empty();
        }
        return dailyReadingRepository
                .findTopByIdMeterIdAndIdReadingDateLessThanEqualOrderByIdReadingDateDesc(
                        MeteringConstants.DEMO_METER_ID, availableThrough)
                .map(ReadingQueryImpl::toRecord);
    }

    @Override
    public BigDecimal meterReadingAtStartOf(LocalDate date) {
        if (!date.isAfter(DailyReadingGenerator.HISTORY_START)) {
            return DailyReadingGenerator.INITIAL_METER_KWH;
        }
        LocalDate previousDay = date.minusDays(1);
        return dailyReadingRepository
                .findByIdMeterIdAndIdReadingDate(MeteringConstants.DEMO_METER_ID, previousDay)
                .map(DailyReadingEntity::getMeterReadingKwh)
                .orElseThrow(() -> new IllegalStateException("Missing daily reading for " + previousDay));
    }

    @Override
    public GenerationStateSnapshot generationState() {
        GenerationStateEntity state = generationStateRepository
                .findById(GenerationStateEntity.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Missing singleton generation_state row (id=1)."));
        return new GenerationStateSnapshot(state.getLastReadingDate(), state.getLastRunAt());
    }

    private static DailyReadingRecord toRecord(DailyReadingEntity entity) {
        return new DailyReadingRecord(
                entity.getReadingDate(),
                entity.getConsumptionKwh(),
                entity.getPvKwh(),
                entity.getGridKwh(),
                entity.getMeterReadingKwh());
    }
}
