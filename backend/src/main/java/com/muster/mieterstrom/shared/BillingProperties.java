package com.muster.mieterstrom.shared;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "billing")
public record BillingProperties(
        int issueDayOfMonth, int collectionDayOfMonth, int announcementLeadDays, BigDecimal vatRate) {}
