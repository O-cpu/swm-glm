package com.muster.mieterstrom.metering.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GeneratedDay(LocalDate date, long consumptionCts, long pvYieldCts, long pvCts, long gridCts) {

    public BigDecimal consumptionKwh() {
        return BigDecimal.valueOf(consumptionCts, 2);
    }

    public BigDecimal pvYieldKwh() {
        return BigDecimal.valueOf(pvYieldCts, 2);
    }

    public BigDecimal pvKwh() {
        return BigDecimal.valueOf(pvCts, 2);
    }

    public BigDecimal gridKwh() {
        return BigDecimal.valueOf(gridCts, 2);
    }
}
