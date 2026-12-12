package com.muster.mieterstrom.account.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "contract")
public class ContractEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "tariff_id", nullable = false)
    private UUID tariffId;

    @Column(name = "contract_number", nullable = false, unique = true, length = 32)
    private String contractNumber;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "notice_period", nullable = false, length = 64)
    private String noticePeriod;

    @Column(name = "payment_method", nullable = false, length = 32)
    private String paymentMethod;

    @Column(name = "account_holder", nullable = false, length = 70)
    private String accountHolder;

    @Column(name = "iban", nullable = false, length = 34)
    private String iban;

    @Column(name = "mandate_reference", nullable = false, length = 64)
    private String mandateReference;

    @Column(name = "mandate_signed_on", nullable = false)
    private LocalDate mandateSignedOn;

    @Column(name = "invoice_delivery", nullable = false, length = 32)
    private String invoiceDelivery;

    protected ContractEntity() {}

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getTariffId() {
        return tariffId;
    }

    public String getContractNumber() {
        return contractNumber;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public String getStatus() {
        return status;
    }

    public String getNoticePeriod() {
        return noticePeriod;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public String getIban() {
        return iban;
    }

    public String getMandateReference() {
        return mandateReference;
    }

    public LocalDate getMandateSignedOn() {
        return mandateSignedOn;
    }

    public String getInvoiceDelivery() {
        return invoiceDelivery;
    }
}
