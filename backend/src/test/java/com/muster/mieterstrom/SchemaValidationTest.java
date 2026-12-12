package com.muster.mieterstrom;

import static org.assertj.core.api.Assertions.assertThat;

import com.muster.mieterstrom.auth.internal.DemoUserInitializer;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

@SpringBootTest
@Import(PostgresTestContainerConfiguration.class)
@ContextConfiguration(initializers = TestJwtKeys.Initializer.class)
class SchemaValidationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DemoUserInitializer demoUserInitializer;

    @Test
    void flywayCreatesAllTablesAndSeedsDemoData() {
        List<String> tables = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_type = 'BASE TABLE'
                ORDER BY table_name
                """, String.class);

        assertThat(tables)
                .contains(
                        "app_user",
                        "contract",
                        "customer",
                        "daily_reading",
                        "generation_state",
                        "invoice",
                        "invoice_line",
                        "meter",
                        "refresh_token",
                        "tariff");

        String username = jdbcTemplate.queryForObject(
                "SELECT username FROM app_user WHERE id = '00000000-0000-4000-8000-000000000001'", String.class);
        String passwordHash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM app_user WHERE id = '00000000-0000-4000-8000-000000000001'", String.class);
        assertThat(username).isEqualTo("demo-user");
        assertThat(passwordHash).startsWith("$argon2id$");

        // Running DemoUserInitializer again must not overwrite an existing password hash
        demoUserInitializer.run(new DefaultApplicationArguments());
        String hashAfterRerun = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM app_user WHERE id = '00000000-0000-4000-8000-000000000001'", String.class);
        assertThat(hashAfterRerun).isEqualTo(passwordHash);

        String contractNumber = jdbcTemplate.queryForObject(
                "SELECT contract_number FROM contract WHERE id = '00000000-0000-4000-8000-000000000003'", String.class);
        assertThat(contractNumber).isEqualTo("VTR-2025-0482");

        Integer tariffCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM tariff", Integer.class);
        assertThat(tariffCount).isEqualTo(2);

        BigDecimal energy2026 = jdbcTemplate.queryForObject(
                "SELECT energy_price_net FROM tariff WHERE id = '00000000-0000-4000-8000-000000000012'",
                BigDecimal.class);
        assertThat(energy2026).isEqualByComparingTo("0.288000");

        Integer invoiceHasStatusColumn = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'invoice'
                  AND column_name = 'status'
                """, Integer.class);
        assertThat(invoiceHasStatusColumn).isZero();
    }
}
