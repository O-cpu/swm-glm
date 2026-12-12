package com.muster.mieterstrom.metering.api;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyReadingRecord(
        LocalDate date, BigDecimal consumptionKwh, BigDecimal pvKwh, BigDecimal gridKwh, BigDecimal meterReadingKwh) {}
