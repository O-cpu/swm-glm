package com.muster.mieterstrom.billing.domain;

import java.time.LocalDate;

public final class InvoiceStatusResolver {

    private InvoiceStatusResolver() {}

    public static InvoiceStatus resolve(LocalDate collectionOn, int announcementLeadDays, LocalDate todayBerlin) {
        if (!todayBerlin.isBefore(collectionOn)) {
            return InvoiceStatus.PAID;
        }
        LocalDate announcementStart = collectionOn.minusDays(announcementLeadDays);
        if (!todayBerlin.isBefore(announcementStart)) {
            return InvoiceStatus.DIRECT_DEBIT_ANNOUNCED;
        }
        return InvoiceStatus.OPEN;
    }
}
