package com.muster.mieterstrom.account.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "meter")
public class MeterEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "contract_id", nullable = false, unique = true)
    private UUID contractId;

    @Column(name = "meter_number", nullable = false, unique = true, length = 32)
    private String meterNumber;

    @Column(name = "malo_id", nullable = false, unique = true, length = 32)
    private String maloId;

    protected MeterEntity() {}

    public UUID getId() {
        return id;
    }

    public UUID getContractId() {
        return contractId;
    }

    public String getMeterNumber() {
        return meterNumber;
    }

    public String getMaloId() {
        return maloId;
    }
}
