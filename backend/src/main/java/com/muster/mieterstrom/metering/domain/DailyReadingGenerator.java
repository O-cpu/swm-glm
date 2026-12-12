package com.muster.mieterstrom.metering.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class DailyReadingGenerator {

    public static final LocalDate HISTORY_START = LocalDate.of(2025, 1, 1);
    public static final long INITIAL_METER_CTS = 1_000_000L;
    public static final BigDecimal INITIAL_METER_KWH = BigDecimal.valueOf(INITIAL_METER_CTS, 2);

    private static final double BASE_CONSUMPTION_KWH = 7.4;
    private static final double PV_PEAK_KWH = 12.5;
    private static final double CLOUD_MEAN = 0.62;
    private static final int VACATION_LENGTH_DAYS = 14;

    private DailyReadingGenerator() {}

    public static YearVacations vacationsForYear(int year) {
        SeededRng rng = new SeededRng(SeededRng.seedOf("vacation:" + year));
        int springOffset = (int) Math.floor(rng.next() * 45.0);
        int autumnOffset = (int) Math.floor(rng.next() * 75.0);
        LocalDate springStart = LocalDate.of(year, 2, 15).plusDays(springOffset);
        LocalDate autumnStart = LocalDate.of(year, 7, 15).plusDays(autumnOffset);
        return new YearVacations(
                new VacationWindow(springStart, springStart.plusDays(VACATION_LENGTH_DAYS)),
                new VacationWindow(autumnStart, autumnStart.plusDays(VACATION_LENGTH_DAYS)));
    }

    public static GeneratedDay generateDay(LocalDate date) {
        return generateDay(date, vacationsForYear(date.getYear()));
    }

    public static GeneratedDay generateDay(LocalDate date, YearVacations vacations) {
        int dayOfYear = date.getDayOfYear();
        int weekday = date.getDayOfWeek().getValue() % 7;
        boolean isWeekend = weekday == 0 || weekday == 6;

        SeededRng rng = new SeededRng(SeededRng.seedOf("day:" + date));
        double consumptionGauss = rng.gauss();
        double cloudGauss = rng.gauss();

        // Trigonometric period is always 365 (including leap years) per Section 9.4.
        double seasonal = 1.0 + 0.12 * Math.cos(2.0 * Math.PI * (dayOfYear - 15) / 365.0);
        double weekendFactor = isWeekend ? 1.12 : 1.0;
        double noise = clamp(1.0 + 0.14 * consumptionGauss, 0.55, 1.5);
        double vacationFactor = vacations.isVacation(date) ? 0.15 : 1.0;
        long consumptionCts =
                Math.round(BASE_CONSUMPTION_KWH * seasonal * weekendFactor * noise * vacationFactor * 100.0);

        double pvShape = 0.08 + 0.92 * (1.0 + Math.sin(2.0 * Math.PI * (dayOfYear - 80) / 365.0)) / 2.0;
        double cloud = clamp(CLOUD_MEAN + 0.25 * cloudGauss, 0.1, 1.0);
        long pvYieldCts = Math.round(PV_PEAK_KWH * pvShape * cloud * 100.0);
        long pvCts = Math.min(pvYieldCts, consumptionCts);
        long gridCts = consumptionCts - pvCts;

        return new GeneratedDay(date, consumptionCts, pvYieldCts, pvCts, gridCts);
    }

    private static double clamp(double value, double lo, double hi) {
        return Math.max(lo, Math.min(hi, value));
    }
}
