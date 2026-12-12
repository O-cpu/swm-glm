package com.muster.mieterstrom.billing.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<InvoiceEntity, UUID> {

    Optional<InvoiceEntity> findByInvoiceNumber(String invoiceNumber);

    Optional<InvoiceEntity> findByContractIdAndBillingMonth(UUID contractId, LocalDate billingMonth);

    List<InvoiceEntity> findByContractIdOrderByBillingMonthDesc(UUID contractId);

    List<InvoiceEntity> findByContractIdAndBillingMonthLessThanEqualOrderByBillingMonthDesc(
            UUID contractId, LocalDate maxBillingMonth);
}
