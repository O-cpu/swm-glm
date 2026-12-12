package com.muster.mieterstrom.metering.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "daily_reading")
public class DailyReadingEntity {

    @EmbeddedId
    private DailyReadingId id;

    @Column(name = "consumption_kwh", nullable = false, precision = 12, scale = 2)
    private BigDecimal consumptionKwh;

    @Column(name = "pv_kwh", nullable = false, precision = 12, scale = 2)
    private BigDecimal pvKwh;

    @Column(name = "grid_kwh", nullable = false, precision = 12, scale = 2)
    private BigDecimal gridKwh;

    @Column(name = "meter_reading_kwh", nullable = false, precision = 14, scale = 2)
    private BigDecimal meterReadingKwh;

    protected DailyReadingEntity() {}

    public DailyReadingEntity(
            UUID meterId,
            LocalDate readingDate,
            BigDecimal consumptionKwh,
            BigDecimal pvKwh,
            BigDecimal gridKwh,
            BigDecimal meterReadingKwh) {
        this.id = new DailyReadingId(meterId, readingDate);
        this.consumptionKwh = consumptionKwh;
        this.pvKwh = pvKwh;
        this.gridKwh = gridKwh;
        this.meterReadingKwh = meterReadingKwh;
    }

    public DailyReadingId getId() {
        return id;
    }

    public UUID getMeterId() {
        return id.getMeterId();
    }

    public LocalDate getReadingDate() {
        return id.getReadingDate();
    }

    public BigDecimal getConsumptionKwh() {
        return consumptionKwh;
    }

    public BigDecimal getPvKwh() {
        return pvKwh;
    }

    public BigDecimal getGridKwh() {
        return gridKwh;
    }

    public BigDecimal getMeterReadingKwh() {
        return meterReadingKwh;
    }
}
