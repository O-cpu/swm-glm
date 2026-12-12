package com.muster.mieterstrom.metering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.muster.mieterstrom.metering.domain.AvailabilityClock;
import com.muster.mieterstrom.metering.domain.DailyReadingGenerator;
import com.muster.mieterstrom.metering.domain.GeneratedDay;
import com.muster.mieterstrom.metering.domain.SeededRng;
import com.muster.mieterstrom.metering.domain.YearVacations;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MeteringDomainTest {

    @Test
    void seedHashAndFirstNextValuesMatchAppendixAVectors() {
        assertSeedAndFirstNext("day:2025-01-01", 236681259, 0.4257888170);
        assertSeedAndFirstNext("vacation:2025", -1072682590, 0.1191844949);
        assertSeedAndFirstNext("vacation:2026", -1072682589, 0.1757570591);
    }

    @Test
    void vacationWindowsAndBoundaryDaysMatchSection93() {
        YearVacations v2025 = DailyReadingGenerator.vacationsForYear(2025);
        assertThat(v2025.spring().startInclusive()).isEqualTo(LocalDate.of(2025, 2, 20));
        assertThat(v2025.spring().endExclusive()).isEqualTo(LocalDate.of(2025, 3, 6));
        assertThat(v2025.autumn().startInclusive()).isEqualTo(LocalDate.of(2025, 8, 11));
        assertThat(v2025.autumn().endExclusive()).isEqualTo(LocalDate.of(2025, 8, 25));

        YearVacations v2026 = DailyReadingGenerator.vacationsForYear(2026);
        assertThat(v2026.spring().startInclusive()).isEqualTo(LocalDate.of(2026, 2, 22));
        assertThat(v2026.spring().endExclusive()).isEqualTo(LocalDate.of(2026, 3, 8));
        assertThat(v2026.autumn().startInclusive()).isEqualTo(LocalDate.of(2026, 9, 12));
        assertThat(v2026.autumn().endExclusive()).isEqualTo(LocalDate.of(2026, 9, 26));

        assertThat(v2025.isVacation(LocalDate.of(2025, 2, 19))).isFalse();
        assertThat(DailyReadingGenerator.generateDay(LocalDate.of(2025, 2, 19)).consumptionKwh())
                .isEqualByComparingTo("9.82");

        assertThat(v2025.isVacation(LocalDate.of(2025, 2, 20))).isTrue();
        assertThat(DailyReadingGenerator.generateDay(LocalDate.of(2025, 2, 20)).consumptionKwh())
                .isEqualByComparingTo("1.23");

        assertThat(v2025.isVacation(LocalDate.of(2025, 3, 5))).isTrue();
        assertThat(DailyReadingGenerator.generateDay(LocalDate.of(2025, 3, 5)).consumptionKwh())
                .isEqualByComparingTo("1.46");

        assertThat(v2025.isVacation(LocalDate.of(2025, 3, 6))).isFalse();
        assertThat(DailyReadingGenerator.generateDay(LocalDate.of(2025, 3, 6)).consumptionKwh())
                .isEqualByComparingTo("7.67");
    }

    @Test
    void allTenPinnedDayVectorsMatchSection94() {
        assertDay("2025-01-01", "9.77", "0.72", "0.72", "9.05");
        assertDay("2025-01-02", "10.08", "0.63", "0.63", "9.45");
        assertDay("2025-01-03", "8.55", "1.10", "1.10", "7.45");
        assertDay("2025-01-04", "8.31", "0.57", "0.57", "7.74");
        assertDay("2025-01-05", "9.77", "0.59", "0.59", "9.18");
        assertDay("2025-01-06", "8.76", "0.78", "0.78", "7.98");
        assertDay("2025-06-21", "6.21", "10.78", "6.21", "0.00");
        assertDay("2025-12-31", "7.93", "0.84", "0.84", "7.09");
        assertDay("2026-01-01", "8.45", "0.48", "0.48", "7.97");
        assertDay("2026-12-10", "8.39", "0.61", "0.61", "7.78");
    }

    @Test
    void pvPlusGridEqualsConsumptionForEveryDayAndAllPinnedMeterReadingsMatch() {
        Map<LocalDate, String> expectedMeterReadings = Map.of(
                LocalDate.of(2025, 1, 1), "10009.77",
                LocalDate.of(2025, 1, 2), "10019.85",
                LocalDate.of(2025, 1, 3), "10028.40",
                LocalDate.of(2025, 1, 4), "10036.71",
                LocalDate.of(2025, 1, 5), "10046.48",
                LocalDate.of(2026, 10, 31), "14711.28",
                LocalDate.of(2026, 11, 30), "14962.58",
                LocalDate.of(2026, 12, 10), "15048.24");

        Map<Integer, YearVacations> vacations = new HashMap<>();
        long meterCts = DailyReadingGenerator.INITIAL_METER_CTS;
        int checkedMeterCount = 0;

        LocalDate start = LocalDate.of(2025, 1, 1);
        LocalDate end = LocalDate.of(2026, 12, 10);
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            YearVacations yearVac = vacations.computeIfAbsent(d.getYear(), DailyReadingGenerator::vacationsForYear);
            GeneratedDay day = DailyReadingGenerator.generateDay(d, yearVac);

            assertThat(day.pvCts() + day.gridCts())
                    .as("pv + grid == consumption on %s", d)
                    .isEqualTo(day.consumptionCts());
            assertThat(day.pvCts()).isLessThanOrEqualTo(day.consumptionCts()).isGreaterThanOrEqualTo(0);
            assertThat(day.gridCts()).isGreaterThanOrEqualTo(0);

            meterCts += day.consumptionCts();
            if (expectedMeterReadings.containsKey(d)) {
                assertThat(BigDecimal.valueOf(meterCts, 2))
                        .as("meter reading on %s", d)
                        .isEqualByComparingTo(expectedMeterReadings.get(d));
                checkedMeterCount++;
            }
        }

        assertThat(checkedMeterCount).isEqualTo(expectedMeterReadings.size());
    }

    @Test
    void availabilityClockRespects0600BerlinCutoffAcrossWinterAndSummerTime() {
        assertThat(AvailabilityClock.availableThrough(fixedClock("2026-12-11T05:59:00+01:00")))
                .isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(AvailabilityClock.availableThrough(fixedClock("2026-12-11T06:00:00+01:00")))
                .isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(AvailabilityClock.availableThrough(fixedClock("2026-12-11T10:15:00+01:00")))
                .isEqualTo(LocalDate.of(2026, 12, 10));

        // Summer time (+02:00)
        assertThat(AvailabilityClock.availableThrough(fixedClock("2026-06-15T05:59:59+02:00")))
                .isEqualTo(LocalDate.of(2026, 6, 13));
        assertThat(AvailabilityClock.availableThrough(fixedClock("2026-06-15T06:00:00+02:00")))
                .isEqualTo(LocalDate.of(2026, 6, 14));
        assertThat(AvailabilityClock.todayBerlin(fixedClock("2026-12-11T00:30:00+01:00")))
                .isEqualTo(LocalDate.of(2026, 12, 11));
    }

    private static void assertSeedAndFirstNext(String key, int expectedSeed, double expectedFirstNext) {
        int seed = SeededRng.seedOf(key);
        assertThat(seed).as("seedOf(%s)", key).isEqualTo(expectedSeed);
        double firstNext = new SeededRng(seed).next();
        assertThat(firstNext).as("first next() for %s", key).isCloseTo(expectedFirstNext, within(1e-9));
    }

    private static void assertDay(
            String isoDate, String expectedKwh, String expectedPvYield, String expectedPvUsed, String expectedGrid) {
        GeneratedDay day = DailyReadingGenerator.generateDay(LocalDate.parse(isoDate));
        assertThat(day.consumptionKwh()).as("consumption on %s", isoDate).isEqualByComparingTo(expectedKwh);
        assertThat(day.pvYieldKwh()).as("pvYield on %s", isoDate).isEqualByComparingTo(expectedPvYield);
        assertThat(day.pvKwh()).as("pvUsed on %s", isoDate).isEqualByComparingTo(expectedPvUsed);
        assertThat(day.gridKwh()).as("grid on %s", isoDate).isEqualByComparingTo(expectedGrid);
        assertThat(day.pvCts() + day.gridCts()).isEqualTo(day.consumptionCts());
    }

    private static Clock fixedClock(String isoOffsetDateTime) {
        return Clock.fixed(OffsetDateTime.parse(isoOffsetDateTime).toInstant(), AvailabilityClock.BERLIN_ZONE);
    }
}
