package com.muster.mieterstrom.web;

import com.muster.mieterstrom.account.api.AccountNotification;
import com.muster.mieterstrom.account.api.AccountSnapshot;
import com.muster.mieterstrom.billing.api.DayConsumptionSummary;
import com.muster.mieterstrom.billing.api.InvoiceDetail;
import com.muster.mieterstrom.billing.api.InvoiceSummary;
import com.muster.mieterstrom.billing.api.MonthConsumptionSummary;
import com.muster.mieterstrom.billing.api.TariffSnapshot;
import com.muster.mieterstrom.billing.api.YearConsumptionSummary;
import com.muster.mieterstrom.billing.domain.CalculatedInvoiceLine;
import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import com.muster.mieterstrom.web.dto.AccountResponse;
import com.muster.mieterstrom.web.dto.ContractInfo;
import com.muster.mieterstrom.web.dto.ContractStatus;
import com.muster.mieterstrom.web.dto.CustomerInfo;
import com.muster.mieterstrom.web.dto.DayAggregateItem;
import com.muster.mieterstrom.web.dto.InvoiceDelivery;
import com.muster.mieterstrom.web.dto.InvoiceDetailResponse;
import com.muster.mieterstrom.web.dto.InvoiceLineResponse;
import com.muster.mieterstrom.web.dto.InvoiceLineType;
import com.muster.mieterstrom.web.dto.InvoiceStatus;
import com.muster.mieterstrom.web.dto.InvoiceSummaryResponse;
import com.muster.mieterstrom.web.dto.MeterInfo;
import com.muster.mieterstrom.web.dto.MonthAggregateItem;
import com.muster.mieterstrom.web.dto.NoticePeriod;
import com.muster.mieterstrom.web.dto.NotificationItem;
import com.muster.mieterstrom.web.dto.NotificationType;
import com.muster.mieterstrom.web.dto.PaymentInfo;
import com.muster.mieterstrom.web.dto.PaymentMethod;
import com.muster.mieterstrom.web.dto.PeriodAggregateResponse;
import com.muster.mieterstrom.web.dto.TariffResponse;
import com.muster.mieterstrom.web.dto.YearAggregateItem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.jspecify.annotations.Nullable;

final class ApiDtoMapper {

    private ApiDtoMapper() {}

    static PeriodAggregateResponse toPeriodAggregateResponse(PeriodAggregate agg) {
        return new PeriodAggregateResponse(
                agg.from(),
                agg.to(),
                agg.days(),
                agg.complete(),
                agg.invoiced(),
                agg.provisional(),
                agg.includesBasePrice(),
                dec2(agg.consumptionKwh()),
                dec2(agg.pvKwh()),
                dec2(agg.gridKwh()),
                dec1(agg.pvSharePercent()),
                dec2(agg.energyCostGross()),
                dec2(agg.baseCostGross()),
                dec2(agg.totalCostGross()),
                dec2(agg.counterfactualGross()),
                dec2(agg.savingsGross()),
                dec2(agg.effectivePriceGrossCt()),
                dec1(agg.co2Kg()),
                agg.invoiceNumber(),
                agg.invoiceExpectedOn());
    }

    static TariffResponse toTariffResponse(TariffSnapshot tariff) {
        return new TariffResponse(
                tariff.name(),
                tariff.validFrom(),
                dec2(tariff.energyPriceGrossCt()),
                dec2(tariff.basePriceGross()),
                tariff.referenceName(),
                dec2(tariff.referenceEnergyPriceGrossCt()),
                dec2(tariff.referenceBasePriceGross()),
                tariff.capPercent(),
                tariff.vatPercent());
    }

    static InvoiceSummaryResponse toInvoiceSummaryResponse(InvoiceSummary summary) {
        return new InvoiceSummaryResponse(
                summary.invoiceNumber(),
                summary.billingMonth().toString(),
                summary.periodStart(),
                summary.periodEnd(),
                summary.issuedOn(),
                summary.collectionOn(),
                InvoiceStatus.fromValue(summary.status().name()),
                dec2(summary.consumptionKwh()),
                dec2(summary.pvKwh()),
                dec2(summary.gridKwh()),
                dec2(summary.netAmount()),
                dec2(summary.vatAmount()),
                dec2(summary.grossAmount()),
                dec2(summary.savingsGross()));
    }

    static InvoiceDetailResponse toInvoiceDetailResponse(InvoiceDetail detail) {
        InvoiceSummary summary = detail.summary();
        return new InvoiceDetailResponse(
                summary.invoiceNumber(),
                summary.billingMonth().toString(),
                summary.periodStart(),
                summary.periodEnd(),
                summary.issuedOn(),
                summary.collectionOn(),
                InvoiceStatus.fromValue(summary.status().name()),
                dec2(summary.consumptionKwh()),
                dec2(summary.pvKwh()),
                dec2(summary.gridKwh()),
                dec2(summary.netAmount()),
                dec2(summary.vatAmount()),
                dec2(summary.grossAmount()),
                dec2(summary.savingsGross()),
                detail.meterNumber(),
                detail.maloId(),
                dec2(detail.meterStartKwh()),
                dec2(detail.meterEndKwh()),
                dec2OrNull(detail.priorYearKwh()),
                dec1OrNull(detail.priorYearDeltaPercent()),
                detail.lines().stream().map(ApiDtoMapper::toInvoiceLineResponse).toList(),
                toTariffResponse(detail.tariff()),
                dec2(detail.counterfactualGross()));
    }

    static InvoiceLineResponse toInvoiceLineResponse(CalculatedInvoiceLine line) {
        return new InvoiceLineResponse(
                line.position(),
                InvoiceLineType.fromValue(line.lineType().name()),
                line.description(),
                line.periodStart(),
                line.periodEnd(),
                dec2(line.quantity()),
                line.unit(),
                dec6(line.unitPriceNet()),
                dec2(line.netAmount()));
    }

    static MonthAggregateItem toMonthAggregateItem(MonthConsumptionSummary month) {
        return new MonthAggregateItem(month.yearMonth().toString(), toPeriodAggregateResponse(month.aggregate()));
    }

    static DayAggregateItem toDayAggregateItem(DayConsumptionSummary day) {
        return new DayAggregateItem(day.date(), toPeriodAggregateResponse(day.aggregate()));
    }

    static YearAggregateItem toYearAggregateItem(YearConsumptionSummary year) {
        return new YearAggregateItem(
                year.year(),
                toPeriodAggregateResponse(year.aggregate()),
                year.months().stream().map(ApiDtoMapper::toMonthAggregateItem).toList());
    }

    static NotificationItem toNotificationItem(AccountNotification notification) {
        return new NotificationItem(
                NotificationType.fromValue(notification.type().name()),
                notification.date(),
                notification.text(),
                notification.invoiceNumber(),
                dec2OrNull(notification.grossAmount()));
    }

    static AccountResponse toAccountResponse(AccountSnapshot account) {
        AccountSnapshot.CustomerDetails customer = account.customer();
        AccountSnapshot.ContractDetails contract = account.contract();
        AccountSnapshot.MeterDetails meter = account.meter();
        AccountSnapshot.PaymentDetails payment = account.payment();

        return new AccountResponse(
                new CustomerInfo(
                        customer.customerNumber(),
                        customer.fullName(),
                        customer.street(),
                        customer.postalCode(),
                        customer.city(),
                        customer.email()),
                new ContractInfo(
                        contract.contractNumber(),
                        contract.startDate(),
                        ContractStatus.fromValue(contract.status()),
                        contract.tariffName(),
                        NoticePeriod.fromValue(contract.noticePeriod())),
                new MeterInfo(
                        meter.meterNumber(),
                        meter.maloId(),
                        meter.lastReadingDate(),
                        dec2OrNull(meter.lastReadingKwh())),
                new PaymentInfo(
                        PaymentMethod.fromValue(payment.paymentMethod()),
                        payment.accountHolder(),
                        payment.iban(),
                        payment.mandateReference(),
                        payment.mandateSignedOn(),
                        InvoiceDelivery.fromValue(payment.invoiceDelivery())),
                toTariffResponse(account.tariff()));
    }

    static String dec1(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    static @Nullable String dec1OrNull(@Nullable BigDecimal value) {
        return value == null ? null : dec1(value);
    }

    static String dec2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static @Nullable String dec2OrNull(@Nullable BigDecimal value) {
        return value == null ? null : dec2(value);
    }

    static String dec6(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
