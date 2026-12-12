package com.muster.mieterstrom.account.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record AccountNotification(
        NotificationTypeCode type,
        LocalDate date,
        String text,
        @Nullable String invoiceNumber,
        @Nullable BigDecimal grossAmount) {}
