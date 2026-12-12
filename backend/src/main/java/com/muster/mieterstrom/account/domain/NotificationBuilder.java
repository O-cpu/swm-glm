package com.muster.mieterstrom.account.domain;

import com.muster.mieterstrom.account.api.AccountNotification;
import com.muster.mieterstrom.account.api.LatestInvoiceNotice;
import com.muster.mieterstrom.account.api.NotificationTypeCode;
import com.muster.mieterstrom.account.api.OpenInvoiceNotice;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class NotificationBuilder {

    public static final LocalDate PRICE_CHANGE_ANNOUNCED_ON = LocalDate.of(2025, 11, 1);

    private static final DateTimeFormatter GERMAN_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String[] GERMAN_MONTHS = {
        "Januar",
        "Februar",
        "März",
        "April",
        "Mai",
        "Juni",
        "Juli",
        "August",
        "September",
        "Oktober",
        "November",
        "Dezember"
    };

    private NotificationBuilder() {}

    public static List<AccountNotification> build(
            @Nullable LocalDate availableThrough,
            @Nullable LatestInvoiceNotice latestInvoice,
            @Nullable OpenInvoiceNotice nextOpenInvoice) {
        List<AccountNotification> items = new ArrayList<>(4);

        if (latestInvoice != null) {
            items.add(new AccountNotification(
                    NotificationTypeCode.INVOICE,
                    latestInvoice.issuedOn(),
                    "Neue Rechnung für " + formatMonthYear(latestInvoice.billingMonth()) + " verfügbar",
                    latestInvoice.invoiceNumber(),
                    latestInvoice.grossAmount().setScale(2, RoundingMode.HALF_UP)));
        }

        if (nextOpenInvoice != null) {
            BigDecimal gross = nextOpenInvoice.grossAmount().setScale(2, RoundingMode.HALF_UP);
            items.add(new AccountNotification(
                    NotificationTypeCode.COLLECTION,
                    nextOpenInvoice.collectionOn(),
                    "Abbuchung am " + GERMAN_DATE.format(nextOpenInvoice.collectionOn()) + ": "
                            + formatGermanEuroAsciiSpace(gross),
                    nextOpenInvoice.invoiceNumber(),
                    gross));
        }

        if (availableThrough != null) {
            items.add(new AccountNotification(
                    NotificationTypeCode.METER, availableThrough, "Zählerstand automatisch übermittelt", null, null));
        }

        items.add(new AccountNotification(
                NotificationTypeCode.PRICE_CHANGE,
                PRICE_CHANGE_ANNOUNCED_ON,
                "Preisanpassung zum 01.01.2026",
                null,
                null));

        return List.copyOf(items);
    }

    public static String formatGermanEuroAsciiSpace(BigDecimal amount) {
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        boolean negative = scaled.signum() < 0;
        String plain = scaled.abs().toPlainString();
        int dot = plain.indexOf('.');
        String intPart = dot >= 0 ? plain.substring(0, dot) : plain;
        String fracPart = dot >= 0 ? plain.substring(dot + 1) : "00";

        StringBuilder grouped = new StringBuilder();
        int len = intPart.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                grouped.append('.');
            }
            grouped.append(intPart.charAt(i));
        }
        return (negative ? "-" : "") + grouped + "," + fracPart + " €";
    }

    private static String formatMonthYear(YearMonth ym) {
        return GERMAN_MONTHS[ym.getMonthValue() - 1] + " " + ym.getYear();
    }
}
