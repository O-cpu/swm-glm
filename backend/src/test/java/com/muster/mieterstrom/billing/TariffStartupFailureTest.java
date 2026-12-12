package com.muster.mieterstrom.billing;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.muster.mieterstrom.MieterstromApplication;
import com.muster.mieterstrom.TestJwtKeys;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class TariffStartupFailureTest {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Test
    void tariffAt91PercentOfReferenceAbortsApplicationStartup() throws Exception {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        // Set 2026 energy_price_net to 91% of reference_energy_price_net (0.320000 * 0.91 = 0.291200)
        try (Connection conn = DriverManager.getConnection(
                        postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                Statement st = conn.createStatement()) {
            st.executeUpdate(
                    "UPDATE tariff SET energy_price_net = 0.291200 WHERE id = '00000000-0000-4000-8000-000000000012'");
        }

        SpringApplication app = new SpringApplication(MieterstromApplication.class);
        app.addInitializers(new TestJwtKeys.Initializer());

        assertThatThrownBy(() -> app.run(
                        "--server.port=0",
                        "--spring.datasource.url=" + postgres.getJdbcUrl(),
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("90 %");
    }
}
