package com.muster.mieterstrom.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.muster.mieterstrom.PostgresTestContainerConfiguration;
import com.muster.mieterstrom.TestJwtKeys;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
@TestPropertySource(properties = "demo.clock=2026-12-01T10:15:00+01:00")
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class EmptyMonthClockApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void onFirstOfDecemberCurrentMonthHasZeroDaysAndNovemberIsCompleteButUninvoiced() throws Exception {
        String token = objectMapper
                .readTree(mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"username":"demo-user","password":"demo-user123"}
                                        """))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("accessToken")
                .asString();

        mockMvc.perform(get("/api/v1/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asOf").value("2026-11-30"))
                .andExpect(jsonPath("$.openItems.count").value(0))
                .andExpect(jsonPath("$.openItems.grossAmount").value("0.00"))
                .andExpect(jsonPath("$.nextCollection").isEmpty())
                .andExpect(jsonPath("$.currentMonth.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.currentMonth.aggregate.days").value(0))
                .andExpect(jsonPath("$.currentMonth.aggregate.complete").value(false))
                .andExpect(jsonPath("$.currentMonth.aggregate.invoiced").value(false))
                .andExpect(jsonPath("$.currentMonth.aggregate.provisional").value(true))
                .andExpect(jsonPath("$.currentMonth.aggregate.consumptionKwh").value("0.00"))
                .andExpect(
                        jsonPath("$.currentMonth.aggregate.invoiceExpectedOn").value("2027-01-02"))
                .andExpect(jsonPath("$.previousMonth.yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.previousMonth.aggregate.days").value(30))
                .andExpect(jsonPath("$.previousMonth.aggregate.complete").value(true))
                .andExpect(jsonPath("$.previousMonth.aggregate.invoiced").value(false))
                .andExpect(jsonPath("$.previousMonth.aggregate.provisional").value(false))
                .andExpect(jsonPath("$.previousMonth.aggregate.invoiceNumber").isEmpty())
                .andExpect(
                        jsonPath("$.previousMonth.aggregate.invoiceExpectedOn").value("2026-12-02"))
                .andExpect(jsonPath("$.previousMonth.aggregate.consumptionKwh").value("251.30"))
                .andExpect(jsonPath("$.previousMonth.aggregate.totalCostGross").value("97.37"))
                .andExpect(jsonPath("$.dailyAverageDeltaPercent").isEmpty())
                .andExpect(jsonPath("$.lastInvoice.invoiceNumber").value("RE-2026-10"))
                .andExpect(jsonPath("$.chartMonths.length()").value(12))
                .andExpect(jsonPath("$.chartMonths[11].yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.chartMonths[11].aggregate.invoiced").value(false))
                .andExpect(jsonPath("$.chartMonths[11].aggregate.invoiceExpectedOn")
                        .value("2026-12-02"));

        // December has 0 available days -> 404 NOT_FOUND
        mockMvc.perform(get("/api/v1/consumption/months/2026-12").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // November is complete and not yet invoiced -> invoiceExpectedOn = 2026-12-02
        mockMvc.perform(get("/api/v1/consumption/months/2026-11").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aggregate.complete").value(true))
                .andExpect(jsonPath("$.aggregate.invoiced").value(false))
                .andExpect(jsonPath("$.aggregate.invoiceNumber").isEmpty())
                .andExpect(jsonPath("$.aggregate.invoiceExpectedOn").value("2026-12-02"))
                .andExpect(jsonPath("$.days.length()").value(30));

        // Only 22 invoices exist (RE-2026-11 is issued on 2026-12-02)
        mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoices.length()").value(22))
                .andExpect(jsonPath("$.invoices[0].invoiceNumber").value("RE-2026-10"));
    }
}
