package com.muster.mieterstrom.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.muster.mieterstrom.PostgresTestContainerConfiguration;
import com.muster.mieterstrom.TestJwtKeys;
import com.muster.mieterstrom.billing.api.BillingQuery;
import com.muster.mieterstrom.billing.api.InvoiceDetail;
import com.muster.mieterstrom.billing.api.InvoiceListResult;
import com.muster.mieterstrom.billing.api.YearConsumptionSummary;
import com.muster.mieterstrom.billing.domain.InvoiceStatus;
import com.muster.mieterstrom.billing.domain.PeriodAggregate;
import com.muster.mieterstrom.catchup.CatchUpCoordinator;
import com.muster.mieterstrom.catchup.CatchUpSummary;
import com.muster.mieterstrom.shared.BerlinClockConfig;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

@SpringBootTest
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class BillingIntegrationTest {

    @Autowired
    private CatchUpCoordinator catchUpCoordinator;

    @Autowired
    private BillingQuery billingQuery;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void goldenClockCreates23ImmutableInvoicesAndMatchesAllTotals() {
        resetAllGeneratedTables();

        Clock goldenClock = fixedClock("2026-12-11T10:15:00+01:00");
        CatchUpSummary firstRun = catchUpCoordinator.catchUp(goldenClock);
        assertThat(firstRun.rowsInserted()).isEqualTo(709);
        assertThat(firstRun.invoicesInserted()).isEqualTo(23);

        // Idempotent second run changes nothing
        CatchUpSummary secondRun = catchUpCoordinator.catchUp(goldenClock);
        assertThat(secondRun.rowsInserted()).isZero();
        assertThat(secondRun.invoicesInserted()).isZero();

        InvoiceListResult list = billingQuery.listInvoices(goldenClock);
        assertThat(list.invoices()).hasSize(23);
        assertThat(list.openCount()).isEqualTo(1);
        assertThat(list.openGrossAmount()).isEqualByComparingTo("97.37");

        BigDecimal expectedPaidSum = list.invoices().stream()
                .filter(inv -> inv.status() == InvoiceStatus.PAID)
                .map(inv -> inv.grossAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(list.paidGrossAmount()).isEqualByComparingTo(expectedPaidSum);

        // Newest invoice is RE-2026-11
        InvoiceDetail nov2026 =
                billingQuery.findInvoice("RE-2026-11", goldenClock).orElseThrow();
        assertThat(nov2026.summary().status()).isEqualTo(InvoiceStatus.DIRECT_DEBIT_ANNOUNCED);
        assertThat(nov2026.summary().grossAmount()).isEqualByComparingTo("97.37");
        assertThat(nov2026.summary().netAmount()).isEqualByComparingTo("81.82");
        assertThat(nov2026.summary().vatAmount()).isEqualByComparingTo("15.55");
        assertThat(nov2026.summary().savingsGross()).isEqualByComparingTo("10.82");
        assertThat(nov2026.meterStartKwh()).isEqualByComparingTo("14711.28");
        assertThat(nov2026.meterEndKwh()).isEqualByComparingTo("14962.58");
        assertThat(nov2026.priorYearKwh()).isEqualByComparingTo("241.62");
        assertThat(nov2026.priorYearDeltaPercent()).isEqualByComparingTo("4.0");
        assertThat(nov2026.annual2025Kwh()).isEqualByComparingTo("2592.24");
        assertThat(nov2026.lines()).hasSize(2);

        // First invoice is RE-2025-01
        InvoiceDetail jan2025 =
                billingQuery.findInvoice("RE-2025-01", goldenClock).orElseThrow();
        assertThat(jan2025.summary().status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(jan2025.summary().grossAmount()).isEqualByComparingTo("94.26");
        assertThat(jan2025.priorYearKwh()).isNull();
        assertThat(jan2025.priorYearDeltaPercent()).isNull();

        // December 2026 invoice does not exist yet
        assertThat(billingQuery.findInvoice("RE-2026-12", goldenClock)).isEmpty();

        // Year consumption summaries match Section 7.7
        List<YearConsumptionSummary> years = billingQuery.listYearConsumptions(goldenClock);
        assertThat(years).hasSize(2);
        assertThat(years.get(0).year()).isEqualTo(2025);
        assertThat(years.get(0).aggregate().consumptionKwh()).isEqualByComparingTo("2592.24");
        assertThat(years.get(0).aggregate().pvKwh()).isEqualByComparingTo("1243.18");
        assertThat(years.get(0).aggregate().savingsGross()).isEqualByComparingTo("106.84");
        assertThat(years.get(1).year()).isEqualTo(2026);
        assertThat(years.get(1).aggregate().consumptionKwh()).isEqualByComparingTo("2456.00");
        assertThat(years.get(1).aggregate().pvKwh()).isEqualByComparingTo("1252.59");
        assertThat(years.get(1).aggregate().savingsGross()).isEqualByComparingTo("107.68");
    }

    @Test
    void statusAcrossAllFiveClocksAndMonthBoundaryCreatesNextInvoiceWithoutAlteringPrevious() {
        resetAllGeneratedTables();

        // Dec 1: Nov complete, not yet invoiced (issue date is Dec 2)
        Clock dec01 = fixedClock("2026-12-01T10:15:00+01:00");
        catchUpCoordinator.catchUp(dec01);
        assertThat(billingQuery.findInvoice("RE-2026-11", dec01)).isEmpty();
        PeriodAggregate novUninvoiced = billingQuery.aggregateMonth(YearMonth.of(2026, 11), dec01);
        assertThat(novUninvoiced.complete()).isTrue();
        assertThat(novUninvoiced.invoiced()).isFalse();
        assertThat(novUninvoiced.provisional()).isFalse();
        assertThat(novUninvoiced.invoiceExpectedOn()).isEqualTo(LocalDate.of(2026, 12, 2));

        // Dec 2: RE-2026-11 issued -> OPEN
        Clock dec02 = fixedClock("2026-12-02T10:15:00+01:00");
        CatchUpSummary issuedNov = catchUpCoordinator.catchUp(dec02);
        assertThat(issuedNov.invoicesInserted()).isEqualTo(1);
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", dec02)
                        .orElseThrow()
                        .summary()
                        .status())
                .isEqualTo(InvoiceStatus.OPEN);

        String novIdBefore = jdbcTemplate.queryForObject(
                "SELECT id::text FROM invoice WHERE invoice_number = 'RE-2026-11'", String.class);

        // Dec 6 -> OPEN; Dec 7 & Dec 11 -> DIRECT_DEBIT_ANNOUNCED; Dec 12 -> PAID
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", fixedClock("2026-12-06T10:15:00+01:00"))
                        .orElseThrow()
                        .summary()
                        .status())
                .isEqualTo(InvoiceStatus.OPEN);
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", fixedClock("2026-12-07T10:15:00+01:00"))
                        .orElseThrow()
                        .summary()
                        .status())
                .isEqualTo(InvoiceStatus.DIRECT_DEBIT_ANNOUNCED);
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", fixedClock("2026-12-11T10:15:00+01:00"))
                        .orElseThrow()
                        .summary()
                        .status())
                .isEqualTo(InvoiceStatus.DIRECT_DEBIT_ANNOUNCED);
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", fixedClock("2026-12-12T10:15:00+01:00"))
                        .orElseThrow()
                        .summary()
                        .status())
                .isEqualTo(InvoiceStatus.PAID);

        // Advance past month boundary to 2027-01-02 -> creates RE-2026-12 once, RE-2026-11 unchanged
        Clock jan02 = fixedClock("2027-01-02T10:15:00+01:00");
        CatchUpSummary issuedDec = catchUpCoordinator.catchUp(jan02);
        assertThat(issuedDec.invoicesInserted()).isEqualTo(1);
        assertThat(billingQuery.findInvoice("RE-2026-12", jan02)).isPresent();

        String novIdAfter = jdbcTemplate.queryForObject(
                "SELECT id::text FROM invoice WHERE invoice_number = 'RE-2026-11'", String.class);
        assertThat(novIdAfter).isEqualTo(novIdBefore);
        assertThat(billingQuery
                        .findInvoice("RE-2026-11", jan02)
                        .orElseThrow()
                        .summary()
                        .grossAmount())
                .isEqualByComparingTo("97.37");
    }

    @Test
    void november2026PdfContainsAllRequiredTextOnOnePageAndExcludesForbiddenTerms() throws Exception {
        resetAllGeneratedTables();
        Clock goldenClock = fixedClock("2026-12-11T10:15:00+01:00");
        catchUpCoordinator.catchUp(goldenClock);

        byte[] pdfBytes =
                billingQuery.renderInvoicePdf("RE-2026-11", goldenClock).orElseThrow();
        assertThat(new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String text = new PDFTextStripper().getText(doc);

            // All 14 mandatory assertion strings from Section 13
            for (String required : List.of(
                    "RE-2026-11",
                    "97,37",
                    "81,82",
                    "15,55",
                    "19 %",
                    "251,30",
                    "14711,28",
                    "14962,58",
                    "50481234567",
                    "1EMU0000000001",
                    "MUSTER company GmbH",
                    "DEMO",
                    "90",
                    "241,62")) {
                assertThat(text).as("PDF must contain '%s'", required).contains(required);
            }

            // Additional Section 13 compliance checks
            assertThat(text)
                    .contains("DEMO — keine echte Rechnung")
                    .contains("0,288000 EUR/kWh")
                    .contains("9,45 EUR/Monat")
                    .contains("DE89 **** **** **** **30 00")
                    .contains("MREF-DEMO-100482")
                    .contains("DE98ZZZ09999999999")
                    .contains("fiktiv")
                    .contains("Ihr Jahresverbrauch 2025: 2.592,24 kWh.")
                    .contains("2.500 kWh/Jahr")
                    .contains("Schlichtungsstelle Energie e.V.")
                    .contains("Friedrichstraße 133, 10117 Berlin")
                    .contains("www.schlichtungsstelle-energie.de")
                    .contains("€");

            // Forbidden strings from Section 23 #5
            String lower = text.toLowerCase(Locale.GERMAN);
            assertThat(lower)
                    .doesNotContain("abschlag")
                    .doesNotContain("15 %")
                    .doesNotContain("spotpreis")
                    .doesNotContain("em energiemanagement");
        }

        // Verify 2025 invoice says "nicht verfügbar" for prior year and omits 2025 annual comparison
        byte[] jan2025Pdf =
                billingQuery.renderInvoicePdf("RE-2025-01", goldenClock).orElseThrow();
        try (PDDocument doc = Loader.loadPDF(jan2025Pdf)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("RE-2025-01").contains("94,26").contains("nicht verfügbar");
            assertThat(text).doesNotContain("Ihr Jahresverbrauch 2025");
        }
    }

    private void resetAllGeneratedTables() {
        jdbcTemplate.update("DELETE FROM invoice_line");
        jdbcTemplate.update("DELETE FROM invoice");
        jdbcTemplate.update("DELETE FROM daily_reading");
        jdbcTemplate.update("UPDATE generation_state SET last_reading_date = NULL, last_run_at = NULL WHERE id = 1");
    }

    private static Clock fixedClock(String isoOffsetDateTime) {
        return Clock.fixed(OffsetDateTime.parse(isoOffsetDateTime).toInstant(), BerlinClockConfig.BERLIN_ZONE);
    }
}
