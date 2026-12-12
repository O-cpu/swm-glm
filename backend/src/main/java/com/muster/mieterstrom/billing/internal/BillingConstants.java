package com.muster.mieterstrom.billing.internal;

import java.time.YearMonth;
import java.util.UUID;

public final class BillingConstants {

    public static final UUID DEMO_CONTRACT_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");
    public static final YearMonth FIRST_BILLING_MONTH = YearMonth.of(2025, 1);

    private BillingConstants() {}
}
