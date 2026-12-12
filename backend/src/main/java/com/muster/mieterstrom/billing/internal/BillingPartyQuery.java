package com.muster.mieterstrom.billing.internal;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class BillingPartyQuery {

    private static final String PARTY_SQL = """
            SELECT
                c.customer_number,
                c.full_name,
                c.street,
                c.postal_code,
                c.city,
                ct.contract_number,
                ct.mandate_reference,
                ct.iban,
                m.meter_number,
                m.malo_id
            FROM contract ct
            JOIN customer c ON c.id = ct.customer_id
            JOIN meter m ON m.contract_id = ct.id
            WHERE ct.id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public BillingPartyQuery(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public BillingPartyInfo loadDemoParty() {
        return jdbcTemplate.queryForObject(
                PARTY_SQL,
                (rs, rowNum) -> new BillingPartyInfo(
                        rs.getString("customer_number"),
                        rs.getString("full_name"),
                        rs.getString("street"),
                        rs.getString("postal_code"),
                        rs.getString("city"),
                        rs.getString("contract_number"),
                        rs.getString("mandate_reference"),
                        rs.getString("iban"),
                        rs.getString("meter_number"),
                        rs.getString("malo_id")),
                BillingConstants.DEMO_CONTRACT_ID);
    }

    public record BillingPartyInfo(
            String customerNumber,
            String customerFullName,
            String customerStreet,
            String customerPostalCode,
            String customerCity,
            String contractNumber,
            String mandateReference,
            String rawIban,
            String meterNumber,
            String maloId) {}
}
