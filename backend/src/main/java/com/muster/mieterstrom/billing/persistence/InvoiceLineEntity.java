package com.muster.mieterstrom.billing.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "invoice_line")
public class InvoiceLineEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "invoice_id", nullable = false, updatable = false)
    private UUID invoiceId;

    @Column(name = "position", nullable = false, updatable = false)
    private int position;

    @Column(name = "line_type", nullable = false, length = 16, updatable = false)
    private String lineType;

    @Column(name = "description", nullable = false, length = 160, updatable = false)
    private String description;

    @Column(name = "period_start", nullable = false, updatable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false, updatable = false)
    private LocalDate periodEnd;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal quantity;

    @Column(name = "unit", nullable = false, length = 16, updatable = false)
    private String unit;

    @Column(name = "unit_price_net", nullable = false, precision = 12, scale = 6, updatable = false)
    private BigDecimal unitPriceNet;

    @Column(name = "net_amount", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal netAmount;

    protected InvoiceLineEntity() {}

    public UUID getId() {
        return id;
    }

    public UUID getInvoiceId() {
        return invoiceId;
    }

    public int getPosition() {
        return position;
    }

    public String getLineType() {
        return lineType;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getUnitPriceNet() {
        return unitPriceNet;
    }

    public BigDecimal getNetAmount() {
        return netAmount;
    }
}
