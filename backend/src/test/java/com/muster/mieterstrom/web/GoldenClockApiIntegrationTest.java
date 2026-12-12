package com.muster.mieterstrom.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.muster.mieterstrom.PostgresTestContainerConfiguration;
import com.muster.mieterstrom.TestJwtKeys;
import com.muster.mieterstrom.auth.domain.InMemoryRateLimiter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
@TestPropertySource(properties = "demo.clock=2026-12-11T10:15:00+01:00")
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class GoldenClockApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InMemoryRateLimiter rateLimiter;

    private String accessToken;

    @BeforeEach
    void setUp() throws Exception {
        rateLimiter.clear();
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo-user","password":"demo-user123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        accessToken = objectMapper
                .readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken")
                .asString();
    }

    @Test
    void goldenClockDashboardConsumptionInvoicesAccountAndSupportMatchSection19() throws Exception {
        // 1. Dashboard (Section 11.5 & Section 19)
        MvcResult dashboardResult = mockMvc.perform(
                        get("/api/v1/dashboard").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asOf").value("2026-12-10"))
                .andExpect(jsonPath("$.header.fullName").value("Alex Mustermann"))
                .andExpect(jsonPath("$.header.customerNumber").value("KD-100482"))
                .andExpect(jsonPath("$.header.contractNumber").value("VTR-2025-0482"))
                .andExpect(jsonPath("$.header.serviceAddress").value("Berliner Straße 1, 73265 Dettingen unter Teck"))
                .andExpect(jsonPath("$.openItems.count").value(1))
                .andExpect(jsonPath("$.openItems.grossAmount").value("97.37"))
                .andExpect(jsonPath("$.openItems.invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.nextCollection.date").value("2026-12-12"))
                .andExpect(jsonPath("$.nextCollection.grossAmount").value("97.37"))
                .andExpect(jsonPath("$.nextCollection.invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.nextCollection.status").value("DIRECT_DEBIT_ANNOUNCED"))
                .andExpect(jsonPath("$.currentMonth.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.currentMonth.aggregate.days").value(10))
                .andExpect(jsonPath("$.currentMonth.aggregate.complete").value(false))
                .andExpect(jsonPath("$.currentMonth.aggregate.invoiced").value(false))
                .andExpect(jsonPath("$.currentMonth.aggregate.provisional").value(true))
                .andExpect(jsonPath("$.currentMonth.aggregate.consumptionKwh").value("85.66"))
                .andExpect(jsonPath("$.currentMonth.aggregate.totalCostGross").value("32.99"))
                .andExpect(jsonPath("$.currentMonth.aggregate.savingsGross").value("3.66"))
                .andExpect(jsonPath("$.currentMonth.aggregate.invoiceNumber").isEmpty())
                .andExpect(
                        jsonPath("$.currentMonth.aggregate.invoiceExpectedOn").value("2027-01-02"))
                .andExpect(jsonPath("$.previousMonth.yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.previousMonth.aggregate.days").value(30))
                .andExpect(jsonPath("$.previousMonth.aggregate.complete").value(true))
                .andExpect(jsonPath("$.previousMonth.aggregate.invoiced").value(true))
                .andExpect(jsonPath("$.previousMonth.aggregate.provisional").value(false))
                .andExpect(jsonPath("$.previousMonth.aggregate.consumptionKwh").value("251.30"))
                .andExpect(jsonPath("$.previousMonth.aggregate.pvKwh").value("34.85"))
                .andExpect(jsonPath("$.previousMonth.aggregate.gridKwh").value("216.45"))
                .andExpect(jsonPath("$.previousMonth.aggregate.pvSharePercent").value("13.9"))
                .andExpect(jsonPath("$.previousMonth.aggregate.energyCostGross").value("86.12"))
                .andExpect(jsonPath("$.previousMonth.aggregate.baseCostGross").value("11.25"))
                .andExpect(jsonPath("$.previousMonth.aggregate.totalCostGross").value("97.37"))
                .andExpect(jsonPath("$.previousMonth.aggregate.counterfactualGross")
                        .value("108.19"))
                .andExpect(jsonPath("$.previousMonth.aggregate.savingsGross").value("10.82"))
                .andExpect(jsonPath("$.previousMonth.aggregate.effectivePriceGrossCt")
                        .value("38.75"))
                .andExpect(jsonPath("$.previousMonth.aggregate.co2Kg").value("14.6"))
                .andExpect(jsonPath("$.previousMonth.aggregate.invoiceNumber").value("RE-2026-11"))
                .andExpect(
                        jsonPath("$.previousMonth.aggregate.invoiceExpectedOn").isEmpty())
                .andExpect(jsonPath("$.dailyAverageDeltaPercent").value("2.3"))
                .andExpect(jsonPath("$.year.year").value(2026))
                .andExpect(jsonPath("$.year.savingsGross").value("107.68"))
                .andExpect(jsonPath("$.year.pvKwh").value("1252.59"))
                .andExpect(jsonPath("$.year.consumptionKwh").value("2456.00"))
                .andExpect(jsonPath("$.tariff.name").value("Mieterstrom Solar"))
                .andExpect(jsonPath("$.tariff.validFrom").value("2026-01-01"))
                .andExpect(jsonPath("$.tariff.energyPriceGrossCt").value("34.27"))
                .andExpect(jsonPath("$.tariff.basePriceGross").value("11.25"))
                .andExpect(jsonPath("$.tariff.referenceEnergyPriceGrossCt").value("38.08"))
                .andExpect(jsonPath("$.tariff.referenceBasePriceGross").value("12.50"))
                .andExpect(jsonPath("$.tariff.capPercent").value("90"))
                .andExpect(jsonPath("$.tariff.vatPercent").value("19"))
                .andExpect(jsonPath("$.lastInvoice.invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.lastInvoice.grossAmount").value("97.37"))
                .andExpect(jsonPath("$.lastInvoice.status").value("DIRECT_DEBIT_ANNOUNCED"))
                .andExpect(jsonPath("$.chartMonths.length()").value(12))
                .andExpect(jsonPath("$.chartMonths[0].yearMonth").value("2025-12"))
                .andExpect(jsonPath("$.chartMonths[11].yearMonth").value("2026-11"))
                .andExpect(
                        jsonPath("$.chartMonths[11].aggregate.totalCostGross").value("97.37"))
                .andExpect(jsonPath("$.recentPv.length()").value(30))
                .andExpect(jsonPath("$.recentPv[0].date").value("2026-11-11"))
                .andExpect(jsonPath("$.recentPv[29].date").value("2026-12-10"))
                .andExpect(jsonPath("$.notifications.length()").value(4))
                .andExpect(jsonPath("$.notifications[0].type").value("INVOICE"))
                .andExpect(jsonPath("$.notifications[0].date").value("2026-12-02"))
                .andExpect(jsonPath("$.notifications[0].text").value("Neue Rechnung für November 2026 verfügbar"))
                .andExpect(jsonPath("$.notifications[0].invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.notifications[0].grossAmount").value("97.37"))
                .andExpect(jsonPath("$.notifications[1].type").value("COLLECTION"))
                .andExpect(jsonPath("$.notifications[1].date").value("2026-12-12"))
                .andExpect(jsonPath("$.notifications[1].text").value("Abbuchung am 12.12.2026: 97,37 €"))
                .andExpect(jsonPath("$.notifications[2].type").value("METER"))
                .andExpect(jsonPath("$.notifications[2].date").value("2026-12-10"))
                .andExpect(jsonPath("$.notifications[2].text").value("Zählerstand automatisch übermittelt"))
                .andExpect(jsonPath("$.notifications[3].type").value("PRICE_CHANGE"))
                .andExpect(jsonPath("$.notifications[3].date").value("2025-11-01"))
                .andExpect(jsonPath("$.notifications[3].text").value("Preisanpassung zum 01.01.2026"))
                .andReturn();

        JsonNode dashboardJson =
                objectMapper.readTree(dashboardResult.getResponse().getContentAsString());
        assertThat(dashboardJson.get("generatedAt").asString()).endsWith("+01:00");
        assertThat(dashboardJson.get("notifications").get(1).get("text").asString())
                .doesNotContain(" ");

        // 2. Consumption years (Section 11.6)
        mockMvc.perform(get("/api/v1/consumption/years").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.years.length()").value(2))
                .andExpect(jsonPath("$.years[0].year").value(2025))
                .andExpect(jsonPath("$.years[0].aggregate.consumptionKwh").value("2592.24"))
                .andExpect(jsonPath("$.years[0].aggregate.pvKwh").value("1243.18"))
                .andExpect(jsonPath("$.years[0].aggregate.totalCostGross").value("961.41"))
                .andExpect(jsonPath("$.years[0].aggregate.savingsGross").value("106.84"))
                .andExpect(jsonPath("$.years[0].months.length()").value(12))
                .andExpect(jsonPath("$.years[1].year").value(2026))
                .andExpect(jsonPath("$.years[1].aggregate.consumptionKwh").value("2456.00"))
                .andExpect(jsonPath("$.years[1].aggregate.pvKwh").value("1252.59"))
                .andExpect(jsonPath("$.years[1].aggregate.savingsGross").value("107.68"))
                .andExpect(jsonPath("$.years[1].months.length()").value(12));

        // 3. Consumption month + day equality (Section 11.6)
        mockMvc.perform(get("/api/v1/consumption/months/2026-11").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.aggregate.totalCostGross").value("97.37"))
                .andExpect(jsonPath("$.days.length()").value(30));

        MvcResult decMonthResult = mockMvc.perform(
                        get("/api/v1/consumption/months/2026-12").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(10))
                .andReturn();
        MvcResult dec10DayResult = mockMvc.perform(
                        get("/api/v1/consumption/days/2026-12-10").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-10"))
                .andExpect(jsonPath("$.aggregate.includesBasePrice").value(false))
                .andExpect(jsonPath("$.aggregate.baseCostGross").value("0.00"))
                .andReturn();

        JsonNode dec10FromMonth = objectMapper
                .readTree(decMonthResult.getResponse().getContentAsString())
                .get("days")
                .get(9);
        JsonNode dec10FromDay =
                objectMapper.readTree(dec10DayResult.getResponse().getContentAsString());
        assertThat(dec10FromDay).isEqualTo(dec10FromMonth);

        // 4. Invoices list, detail, and PDF download (Section 11.7)
        MvcResult invoicesResult = mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(1))
                .andExpect(jsonPath("$.openGrossAmount").value("97.37"))
                .andExpect(jsonPath("$.invoices.length()").value(23))
                .andExpect(jsonPath("$.invoices[0].invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.invoices[0].status").value("DIRECT_DEBIT_ANNOUNCED"))
                .andExpect(jsonPath("$.invoices[0].grossAmount").value("97.37"))
                .andExpect(jsonPath("$.invoices[1].invoiceNumber").value("RE-2026-10"))
                .andExpect(jsonPath("$.invoices[1].status").value("PAID"))
                .andExpect(jsonPath("$.invoices[22].invoiceNumber").value("RE-2025-01"))
                .andExpect(jsonPath("$.invoices[22].grossAmount").value("94.26"))
                .andExpect(jsonPath("$.invoices[22].status").value("PAID"))
                .andReturn();

        JsonNode invoicesJson =
                objectMapper.readTree(invoicesResult.getResponse().getContentAsString());
        BigDecimal expectedPaidSum = BigDecimal.ZERO;
        for (JsonNode inv : invoicesJson.get("invoices")) {
            if ("PAID".equals(inv.get("status").asString())) {
                expectedPaidSum = expectedPaidSum.add(
                        new BigDecimal(inv.get("grossAmount").asString()));
            }
        }
        assertThat(new BigDecimal(invoicesJson.get("paidGrossAmount").asString()))
                .isEqualByComparingTo(expectedPaidSum);

        mockMvc.perform(get("/api/v1/invoices/RE-2026-11").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meterNumber").value("1EMU0000000001"))
                .andExpect(jsonPath("$.maloId").value("50481234567"))
                .andExpect(jsonPath("$.meterStartKwh").value("14711.28"))
                .andExpect(jsonPath("$.meterEndKwh").value("14962.58"))
                .andExpect(jsonPath("$.priorYearKwh").value("241.62"))
                .andExpect(jsonPath("$.priorYearDeltaPercent").value("4.0"))
                .andExpect(jsonPath("$.counterfactualGross").value("108.19"))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].position").value(1))
                .andExpect(jsonPath("$.lines[0].lineType").value("ENERGY"))
                .andExpect(jsonPath("$.lines[0].unitPriceNet").value("0.288000"))
                .andExpect(jsonPath("$.lines[0].netAmount").value("72.37"))
                .andExpect(jsonPath("$.lines[1].position").value(2))
                .andExpect(jsonPath("$.lines[1].lineType").value("BASE"))
                .andExpect(jsonPath("$.lines[1].unitPriceNet").value("9.450000"))
                .andExpect(jsonPath("$.lines[1].netAmount").value("9.45"));

        // 2025 invoice has null priorYear fields
        mockMvc.perform(get("/api/v1/invoices/RE-2025-01").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priorYearKwh").isEmpty())
                .andExpect(jsonPath("$.priorYearDeltaPercent").isEmpty());

        MvcResult pdfResult = mockMvc.perform(
                        get("/api/v1/invoices/RE-2026-11/pdf").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(
                                HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Rechnung_RE-2026-11.pdf\""))
                .andReturn();
        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        // 5. Account (Section 11.8)
        mockMvc.perform(get("/api/v1/account").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.customerNumber").value("KD-100482"))
                .andExpect(jsonPath("$.customer.fullName").value("Alex Mustermann"))
                .andExpect(jsonPath("$.customer.street").value("Berliner Straße 1"))
                .andExpect(jsonPath("$.customer.postalCode").value("73265"))
                .andExpect(jsonPath("$.customer.city").value("Dettingen unter Teck"))
                .andExpect(jsonPath("$.customer.email").value("alex.mustermann@example.com"))
                .andExpect(jsonPath("$.contract.contractNumber").value("VTR-2025-0482"))
                .andExpect(jsonPath("$.contract.startDate").value("2025-01-01"))
                .andExpect(jsonPath("$.contract.status").value("ACTIVE"))
                .andExpect(jsonPath("$.contract.tariffName").value("Mieterstrom Solar"))
                .andExpect(jsonPath("$.contract.noticePeriod").value("ONE_MONTH_TO_MONTH_END"))
                .andExpect(jsonPath("$.meter.meterNumber").value("1EMU0000000001"))
                .andExpect(jsonPath("$.meter.maloId").value("50481234567"))
                .andExpect(jsonPath("$.meter.lastReadingDate").value("2026-12-10"))
                .andExpect(jsonPath("$.meter.lastReadingKwh").value("15048.24"))
                .andExpect(jsonPath("$.payment.paymentMethod").value("SEPA_DIRECT_DEBIT"))
                .andExpect(jsonPath("$.payment.accountHolder").value("Alex Mustermann"))
                .andExpect(jsonPath("$.payment.iban").value("DE89370400440532013000"))
                .andExpect(jsonPath("$.payment.mandateReference").value("MREF-DEMO-100482"))
                .andExpect(jsonPath("$.payment.mandateSignedOn").value("2024-12-15"))
                .andExpect(jsonPath("$.payment.invoiceDelivery").value("EMAIL"))
                .andExpect(jsonPath("$.tariff.energyPriceGrossCt").value("34.27"));

        // 6. Support content (Section 11.9 & Appendix B + forbidden words)
        MvcResult supportResult = mockMvc.perform(
                        get("/api/v1/content/support").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contact.supplierName").value("MUSTER company GmbH"))
                .andExpect(jsonPath("$.contact.email").value("service@muster-mieterstrom.example"))
                .andExpect(jsonPath("$.contact.phone").value("+49 711 0000000"))
                .andExpect(jsonPath("$.contact.serviceHours").value("Mo–Fr 8:00–18:00"))
                .andExpect(jsonPath("$.faq.length()").value(5))
                .andReturn();
        String supportBody = supportResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String supportLower = supportBody.toLowerCase(Locale.ROOT);
        assertThat(supportLower)
                .doesNotContain("abschlag")
                .doesNotContain("15 %")
                .doesNotContain("15%")
                .doesNotContain("em energiemanagement");
    }

    @Test
    void enforcesAuthOutOfRange404AndBadPath400() throws Exception {
        // Unauthenticated requests get 401 UNAUTHENTICATED
        mockMvc.perform(get("/api/v1/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/invoices/RE-2026-11/pdf"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/account"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/content/support"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        // Out-of-range dates/months and unknown invoices -> 404 NOT_FOUND
        for (String path : new String[] {
            "/api/v1/consumption/days/2026-12-11",
            "/api/v1/consumption/days/2026-12-12",
            "/api/v1/consumption/days/2024-12-31",
            "/api/v1/consumption/months/2027-01",
            "/api/v1/consumption/months/2024-12",
            "/api/v1/invoices/RE-2026-12",
            "/api/v1/invoices/RE-2026-12/pdf"
        }) {
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer()))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }

        // Bad path formats -> 400 BAD_REQUEST
        for (String path : new String[] {
            "/api/v1/consumption/months/2026-13",
            "/api/v1/consumption/months/bad-month",
            "/api/v1/consumption/days/not-a-date",
            "/api/v1/invoices/INVALID",
            "/api/v1/invoices/INVALID/pdf"
        }) {
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer()))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }

        // Unknown JSON field on payment-details -> 400 BAD_REQUEST
        mockMvc.perform(post("/api/v1/account/payment-details")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "SEPA_DIRECT_DEBIT",
                                  "accountHolder": "Alex Mustermann",
                                  "iban": "DE89370400440532013000",
                                  "invoiceDelivery": "EMAIL",
                                  "unexpected": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void paymentValidationAndTerminationKeepDemoAccountUnchanged() throws Exception {
        JsonNode accountBefore = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/account").header(HttpHeaders.AUTHORIZATION, bearer()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString());

        // Invalid IBAN checksum -> 422 VALIDATION_ERROR
        mockMvc.perform(post("/api/v1/account/payment-details")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "SEPA_DIRECT_DEBIT",
                                  "accountHolder": "Alex Mustermann",
                                  "iban": "DE00370400440532013000",
                                  "invoiceDelivery": "EMAIL"
                                }
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("iban"))
                .andExpect(jsonPath("$.errors[0].message").value("iban.invalid"));

        // Collect multiple field errors simultaneously
        mockMvc.perform(post("/api/v1/account/payment-details")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "SEPA_DIRECT_DEBIT",
                                  "accountHolder": "Alex 999",
                                  "iban": "",
                                  "invoiceDelivery": "FAX"
                                }
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[0].message").value("invoiceDelivery.invalid"))
                .andExpect(jsonPath("$.errors[1].message").value("accountHolder.invalid"))
                .andExpect(jsonPath("$.errors[2].message").value("iban.required"));

        // Valid SEPA payload -> 403 DEMO_READ_ONLY
        mockMvc.perform(post("/api/v1/account/payment-details")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "SEPA_DIRECT_DEBIT",
                                  "accountHolder": "Erika Mustermann",
                                  "iban": "DE89 3704 0044 0532 0130 00",
                                  "invoiceDelivery": "POSTAL"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("DEMO_READ_ONLY"));

        // Valid BANK_TRANSFER with empty IBAN -> 403 DEMO_READ_ONLY
        mockMvc.perform(post("/api/v1/account/payment-details")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "BANK_TRANSFER",
                                  "accountHolder": "Erika Mustermann",
                                  "iban": "",
                                  "invoiceDelivery": "POSTAL"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEMO_READ_ONLY"));

        // Termination with empty body -> 403 DEMO_READ_ONLY
        mockMvc.perform(post("/api/v1/account/termination").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("DEMO_READ_ONLY"));

        // Next read of /api/v1/account is deep-equal to before
        JsonNode accountAfter = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/account").header(HttpHeaders.AUTHORIZATION, bearer()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString());
        assertThat(accountAfter).isEqualTo(accountBefore);
    }

    @Test
    void writeEndpointsAreRateLimitedAt30RequestsPer15Minutes() throws Exception {
        for (int i = 0; i < 30; i++) {
            mockMvc.perform(post("/api/v1/account/termination").header(HttpHeaders.AUTHORIZATION, bearer()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("DEMO_READ_ONLY"));
        }

        mockMvc.perform(post("/api/v1/account/termination").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }

    private String bearer() {
        return "Bearer " + accessToken;
    }
}
