package com.muster.mieterstrom.metering.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class DailyReadingId implements Serializable {

    @Column(name = "meter_id", nullable = false, updatable = false)
    private UUID meterId;

    @Column(name = "reading_date", nullable = false, updatable = false)
    private LocalDate readingDate;

    protected DailyReadingId() {}

    public DailyReadingId(UUID meterId, LocalDate readingDate) {
        this.meterId = meterId;
        this.readingDate = readingDate;
    }

    public UUID getMeterId() {
        return meterId;
    }

    public LocalDate getReadingDate() {
        return readingDate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DailyReadingId that)) {
            return false;
        }
        return Objects.equals(meterId, that.meterId) && Objects.equals(readingDate, that.readingDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(meterId, readingDate);
    }
}
