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
@TestPropertySource(properties = "demo.clock=2026-12-12T10:15:00+01:00")
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class PaidClockApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void onCollectionDayNovemberInvoiceIsPaidAndCollectionNotificationIsOmitted() throws Exception {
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
                .andExpect(jsonPath("$.asOf").value("2026-12-11"))
                .andExpect(jsonPath("$.openItems.count").value(0))
                .andExpect(jsonPath("$.openItems.grossAmount").value("0.00"))
                .andExpect(jsonPath("$.openItems.invoiceNumber").isEmpty())
                .andExpect(jsonPath("$.nextCollection").isEmpty())
                .andExpect(jsonPath("$.lastInvoice.invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.lastInvoice.status").value("PAID"))
                .andExpect(jsonPath("$.notifications.length()").value(3))
                .andExpect(jsonPath("$.notifications[0].type").value("INVOICE"))
                .andExpect(jsonPath("$.notifications[1].type").value("METER"))
                .andExpect(jsonPath("$.notifications[1].date").value("2026-12-11"))
                .andExpect(jsonPath("$.notifications[2].type").value("PRICE_CHANGE"));

        mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(0))
                .andExpect(jsonPath("$.openGrossAmount").value("0.00"))
                .andExpect(jsonPath("$.invoices[0].invoiceNumber").value("RE-2026-11"))
                .andExpect(jsonPath("$.invoices[0].status").value("PAID"));
    }
}
