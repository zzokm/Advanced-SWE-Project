package com.paylink.payment.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.service.FeeService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

class FeeModuleAdapterTest {

    @Test
    void electricityBillGetsTheFixedFee() {
        EmbeddedDatabase db =
                new EmbeddedDatabaseBuilder()
                        .setType(EmbeddedDatabaseType.H2)
                        .generateUniqueName(true)
                        .build();
        try {
            JdbcTemplate jdbc = new JdbcTemplate(db);
            jdbc.execute("create table billers (id uuid, code varchar(50))");
            jdbc.execute(
                    "create table services (id uuid, biller_id uuid, service_type varchar(50))");
            UUID biller = UUID.randomUUID();
            UUID service = UUID.randomUUID();
            jdbc.update("insert into billers values (?, ?)", biller, "ELECTROCO");
            jdbc.update("insert into services values (?, ?, ?)", service, biller, "ELECTRICITY");
            FeeService fees =
                    new FeeService(
                            new FeeProperties(
                                    new BigDecimal("2.50"),
                                    new BigDecimal("2.50"),
                                    new FeeProperties.Mobile(
                                            new BigDecimal("0.015"), new BigDecimal("1.00")),
                                    new FeeProperties.Internet(
                                            new BigDecimal("200.00"),
                                            new BigDecimal("2.00"),
                                            new BigDecimal("4.00")),
                                    new BigDecimal("0.40"),
                                    List.of()));

            FeeModuleAdapter adapter = new FeeModuleAdapter(fees, jdbc, Clock.systemUTC());

            assertThat(adapter.calculateFee(biller, service, new BigDecimal("350.00")))
                    .isEqualByComparingTo("2.50");
        } finally {
            db.shutdown();
        }
    }
}
