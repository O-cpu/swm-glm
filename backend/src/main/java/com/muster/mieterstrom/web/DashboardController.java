package com.muster.mieterstrom.web;

import com.muster.mieterstrom.account.api.AccountNotification;
import com.muster.mieterstrom.account.api.AccountService;
import com.muster.mieterstrom.account.api.AccountSnapshot;
import com.muster.mieterstrom.account.api.LatestInvoiceNotice;
import com.muster.mieterstrom.account.api.OpenInvoiceNotice;
import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.DashboardBillingSnapshot;
import com.muster.mieterstrom.billing.api.InvoiceSummary;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.metering.api.GenerationStateSnapshot;
import com.muster.mieterstrom.metering.api.ReadingQuery;
import com.muster.mieterstrom.shared.BerlinClockConfig;
import com.muster.mieterstrom.web.api.DashboardApi;
import com.muster.mieterstrom.web.dto.DashboardHeaderSummary;
import com.muster.mieterstrom.web.dto.DashboardResponse;
import com.muster.mieterstrom.web.dto.DashboardYearSummary;
import com.muster.mieterstrom.web.dto.InvoiceStatus;
import com.muster.mieterstrom.web.dto.NextCollectionSummary;
import com.muster.mieterstrom.web.dto.OpenItemsSummary;
import com.muster.mieterstrom.web.dto.RecentPvPoint;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController implements DashboardApi {

    private static final int RECENT_PV_DAYS = 30;

    private final CatchUpCoordinator catchUpCoordinator;
    private final ReadingQuery readingQuery;
    private final BillingQuery billingQuery;
    private final AccountService accountService;
    private final Clock clock;

    public DashboardController(
            CatchUpCoordinator catchUpCoordinator,
            ReadingQuery readingQuery,
            BillingQuery billingQuery,
            AccountService accountService,
            Clock clock) {
        this.catchUpCoordinator = catchUpCoordinator;
        this.readingQuery = readingQuery;
        this.billingQuery = billingQuery;
        this.accountService = accountService;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<DashboardResponse> getDashboard() {
        catchUpCoordinator.ensureUpToDate();

        LocalDate availableThrough = readingQuery.availableThrough(clock);
        GenerationStateSnapshot state = readingQuery.generationState();
        Instant generatedInstant = state.lastRunAt() != null ? state.lastRunAt() : clock.instant();
        OffsetDateTime generatedAt =
                generatedInstant.atZone(BerlinClockConfig.BERLIN_ZONE).toOffsetDateTime();

        DashboardBillingSnapshot billing = billingQuery.dashboardSnapshot(clock);
        AccountSnapshot account = accountService.getAccount(clock);

        List<RecentPvPoint> recentPv =
                readingQuery
                        .findRange(availableThrough.minusDays(RECENT_PV_DAYS - 1L), availableThrough, clock)
                        .stream()
                        .map(r -> new RecentPvPoint(r.date(), ApiDtoMapper.dec2(r.pvKwh())))
                        .toList();

        InvoiceSummary lastInvoice = billing.lastInvoice();
        LatestInvoiceNotice latestNotice = lastInvoice != null
                ? new LatestInvoiceNotice(
                        lastInvoice.invoiceNumber(),
                        lastInvoice.billingMonth(),
                        lastInvoice.issuedOn(),
                        lastInvoice.grossAmount())
                : null;
        DashboardBillingSnapshot.NextCollectionInfo nextCol = billing.nextCollection();
        OpenInvoiceNotice openNotice = nextCol != null
                ? new OpenInvoiceNotice(nextCol.invoiceNumber(), nextCol.date(), nextCol.grossAmount())
                : null;
        List<AccountNotification> notifications =
                accountService.buildNotifications(availableThrough, latestNotice, openNotice);

        DashboardResponse response = new DashboardResponse(
                availableThrough,
                generatedAt,
                new DashboardHeaderSummary(
                        account.customer().fullName(),
                        account.customer().customerNumber(),
                        account.contract().contractNumber(),
                        account.serviceAddress()),
                new OpenItemsSummary(
                        billing.openCount(), ApiDtoMapper.dec2(billing.openGrossAmount()), billing.openInvoiceNumber()),
                nextCol != null
                        ? new NextCollectionSummary(
                                nextCol.date(),
                                ApiDtoMapper.dec2(nextCol.grossAmount()),
                                nextCol.invoiceNumber(),
                                InvoiceStatus.fromValue(nextCol.status().name()))
                        : null,
                ApiDtoMapper.toMonthAggregateItem(billing.currentMonth()),
                billing.previousMonth() != null ? ApiDtoMapper.toMonthAggregateItem(billing.previousMonth()) : null,
                ApiDtoMapper.dec1OrNull(billing.dailyAverageDeltaPercent()),
                new DashboardYearSummary(
                        billing.year(),
                        ApiDtoMapper.dec2(billing.yearSavingsGross()),
                        ApiDtoMapper.dec2(billing.yearPvKwh()),
                        ApiDtoMapper.dec2(billing.yearConsumptionKwh())),
                ApiDtoMapper.toTariffResponse(billing.tariff()),
                lastInvoice != null ? ApiDtoMapper.toInvoiceSummaryResponse(lastInvoice) : null,
                billing.chartMonths().stream()
                        .map(ApiDtoMapper::toMonthAggregateItem)
                        .toList(),
                recentPv,
                notifications.stream().map(ApiDtoMapper::toNotificationItem).toList());

        return ResponseEntity.ok(response);
    }
}
