package com.muster.mieterstrom.account.api;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

public interface AccountService {

    AccountSnapshot getAccount(Clock clock);

    void validatePaymentDetailsAndRejectDemoWrite(PaymentDetailsCommand command);

    void rejectDemoTermination();

    List<AccountNotification> buildNotifications(
            @Nullable LocalDate availableThrough,
            @Nullable LatestInvoiceNotice latestInvoice,
            @Nullable OpenInvoiceNotice nextOpenInvoice);
}
