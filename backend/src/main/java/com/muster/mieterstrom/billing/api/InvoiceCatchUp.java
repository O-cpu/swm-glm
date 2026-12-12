package com.muster.mieterstrom.billing.api;

import java.time.Clock;

public interface InvoiceCatchUp {

    int catchUpInvoices(Clock clock);
}
