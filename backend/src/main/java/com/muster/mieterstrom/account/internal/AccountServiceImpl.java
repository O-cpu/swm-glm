package com.muster.mieterstrom.account.internal;

import com.muster.mieterstrom.account.api.AccountNotification;
import com.muster.mieterstrom.account.api.AccountService;
import com.muster.mieterstrom.account.api.AccountSnapshot;
import com.muster.mieterstrom.account.api.LatestInvoiceNotice;
import com.muster.mieterstrom.account.api.OpenInvoiceNotice;
import com.muster.mieterstrom.account.api.PaymentDetailsCommand;
import com.muster.mieterstrom.account.domain.NotificationBuilder;
import com.muster.mieterstrom.account.domain.PaymentDetailsValidator;
import com.muster.mieterstrom.account.persistence.ContractEntity;
import com.muster.mieterstrom.account.persistence.ContractRepository;
import com.muster.mieterstrom.account.persistence.CustomerEntity;
import com.muster.mieterstrom.account.persistence.CustomerRepository;
import com.muster.mieterstrom.account.persistence.MeterEntity;
import com.muster.mieterstrom.account.persistence.MeterRepository;
import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.TariffSnapshot;
import com.muster.mieterstrom.metering.api.DailyReadingRecord;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.shared.ApiProblemException;
import com.muster.mieterstrom.shared.FieldViolation;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountServiceImpl implements AccountService {

    private final CustomerRepository customerRepository;
    private final ContractRepository contractRepository;
    private final MeterRepository meterRepository;
    private final ReadingQuery readingQuery;
    private final BillingQuery billingQuery;

    public AccountServiceImpl(
            CustomerRepository customerRepository,
            ContractRepository contractRepository,
            MeterRepository meterRepository,
            ReadingQuery readingQuery,
            BillingQuery billingQuery) {
        this.customerRepository = customerRepository;
        this.contractRepository = contractRepository;
        this.meterRepository = meterRepository;
        this.readingQuery = readingQuery;
        this.billingQuery = billingQuery;
    }

    @Override
    public AccountSnapshot getAccount(Clock clock) {
        CustomerEntity customer = customerRepository
                .findById(AccountConstants.DEMO_CUSTOMER_ID)
                .orElseThrow(() -> new IllegalStateException("Demo customer missing."));
        ContractEntity contract = contractRepository
                .findById(AccountConstants.DEMO_CONTRACT_ID)
                .orElseThrow(() -> new IllegalStateException("Demo contract missing."));
        MeterEntity meter = meterRepository
                .findById(AccountConstants.DEMO_METER_ID)
                .orElseThrow(() -> new IllegalStateException("Demo meter missing."));

        Optional<DailyReadingRecord> latestReading = readingQuery.findLatest(clock);
        TariffSnapshot currentTariff = billingQuery.currentTariff(clock);

        return new AccountSnapshot(
                new AccountSnapshot.CustomerDetails(
                        customer.getCustomerNumber(),
                        customer.getFullName(),
                        customer.getStreet(),
                        customer.getPostalCode(),
                        customer.getCity(),
                        customer.getEmail()),
                new AccountSnapshot.ContractDetails(
                        contract.getContractNumber(),
                        contract.getStartDate(),
                        contract.getStatus(),
                        currentTariff.name(),
                        contract.getNoticePeriod()),
                new AccountSnapshot.MeterDetails(
                        meter.getMeterNumber(),
                        meter.getMaloId(),
                        latestReading.map(DailyReadingRecord::date).orElse(null),
                        latestReading
                                .map(r -> r.meterReadingKwh().setScale(2, RoundingMode.HALF_UP))
                                .orElse(null)),
                new AccountSnapshot.PaymentDetails(
                        contract.getPaymentMethod(),
                        contract.getAccountHolder(),
                        contract.getIban(),
                        contract.getMandateReference(),
                        contract.getMandateSignedOn(),
                        contract.getInvoiceDelivery()),
                currentTariff);
    }

    @Override
    public void validatePaymentDetailsAndRejectDemoWrite(PaymentDetailsCommand command) {
        List<FieldViolation> errors = PaymentDetailsValidator.validate(
                command.paymentMethod(), command.accountHolder(), command.iban(), command.invoiceDelivery());
        if (!errors.isEmpty()) {
            throw ApiProblemException.validation(errors);
        }
        throw ApiProblemException.demoReadOnly();
    }

    @Override
    public void rejectDemoTermination() {
        throw ApiProblemException.demoReadOnly();
    }

    @Override
    public List<AccountNotification> buildNotifications(
            @Nullable LocalDate availableThrough,
            @Nullable LatestInvoiceNotice latestInvoice,
            @Nullable OpenInvoiceNotice nextOpenInvoice) {
        return NotificationBuilder.build(availableThrough, latestInvoice, nextOpenInvoice);
    }
}
