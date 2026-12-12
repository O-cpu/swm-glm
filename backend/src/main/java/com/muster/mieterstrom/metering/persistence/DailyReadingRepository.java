package com.muster.mieterstrom.metering.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyReadingRepository extends JpaRepository<DailyReadingEntity, DailyReadingId> {

    Optional<DailyReadingEntity> findByIdMeterIdAndIdReadingDate(UUID meterId, LocalDate readingDate);

    List<DailyReadingEntity> findByIdMeterIdAndIdReadingDateBetweenOrderByIdReadingDateAsc(
            UUID meterId, LocalDate startInclusive, LocalDate endInclusive);

    Optional<DailyReadingEntity> findTopByIdMeterIdAndIdReadingDateLessThanEqualOrderByIdReadingDateDesc(
            UUID meterId, LocalDate maxDate);

    Optional<DailyReadingEntity> findTopByIdMeterIdOrderByIdReadingDateDesc(UUID meterId);
}
