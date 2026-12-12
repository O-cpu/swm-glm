package com.muster.mieterstrom.billing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DayConsumption(LocalDate date, BigDecimal consumptionKwh, BigDecimal pvKwh, BigDecimal gridKwh) {}
