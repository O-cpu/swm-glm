package com.muster.mieterstrom.billing.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "invoice")
public class InvoiceEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "contract_id", nullable = false, updatable = false)
    private UUID contractId;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 32, updatable = false)
    private String invoiceNumber;

    @Column(name = "billing_month", nullable = false, updatable = false)
    private LocalDate billingMonth;

    @Column(name = "period_start", nullable = false, updatable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false, updatable = false)
    private LocalDate periodEnd;

    @Column(name = "issued_on", nullable = false, updatable = false)
    private LocalDate issuedOn;

    @Column(name = "collection_on", nullable = false, updatable = false)
    private LocalDate collectionOn;

    @Column(name = "consumption_kwh", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal consumptionKwh;

    @Column(name = "pv_kwh", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal pvKwh;

    @Column(name = "grid_kwh", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal gridKwh;

    @Column(name = "meter_start_kwh", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal meterStartKwh;

    @Column(name = "meter_end_kwh", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal meterEndKwh;

    @Column(name = "prior_year_kwh", precision = 12, scale = 2, updatable = false)
    private BigDecimal priorYearKwh;

    @Column(name = "energy_net", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal energyNet;

    @Column(name = "base_net", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal baseNet;

    @Column(name = "net_amount", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal netAmount;

    @Column(name = "vat_amount", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal vatAmount;

    @Column(name = "gross_amount", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal grossAmount;

    @Column(name = "counterfactual_gross", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal counterfactualGross;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, columnDefinition = "char(3)", updatable = false)
    private String currency;

    protected InvoiceEntity() {}

    public UUID getId() {
        return id;
    }

    public UUID getContractId() {
        return contractId;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public LocalDate getBillingMonth() {
        return billingMonth;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public LocalDate getCollectionOn() {
        return collectionOn;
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

    public BigDecimal getMeterStartKwh() {
        return meterStartKwh;
    }

    public BigDecimal getMeterEndKwh() {
        return meterEndKwh;
    }

    public BigDecimal getPriorYearKwh() {
        return priorYearKwh;
    }

    public BigDecimal getEnergyNet() {
        return energyNet;
    }

    public BigDecimal getBaseNet() {
        return baseNet;
    }

    public BigDecimal getNetAmount() {
        return netAmount;
    }

    public BigDecimal getVatAmount() {
        return vatAmount;
    }

    public BigDecimal getGrossAmount() {
        return grossAmount;
    }

    public BigDecimal getCounterfactualGross() {
        return counterfactualGross;
    }

    public String getCurrency() {
        return currency;
    }
}
