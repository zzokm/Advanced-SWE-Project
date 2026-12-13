package com.paylink.biller.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class BillerCatalogService {
    private final JdbcTemplate jdbc;

    public BillerCatalogService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns a biller's display name by its catalog UUID, including inactive billers. */
    public Optional<String> findNameById(UUID billerId) {
        return jdbc.query("select name from billers where id = ?", rs ->
                rs.next() ? Optional.of(rs.getString("name")) : Optional.empty(), billerId);
    }

    public List<BillerSummary> listActive() {
        return jdbc.query("select b.code, b.name, b.protocol, b.is_active, s.name as service_name, "
                        + "s.service_type, s.min_amount, s.max_amount, f.field_name, f.label, f.is_required "
                        + "from billers b left join services s on s.biller_id=b.id and s.is_active=true "
                        + "left join biller_input_fields f on f.service_id=s.id "
                        + "where b.is_active=true order by b.code, s.name, f.field_name",
                rs -> {
                    java.util.Map<String, BillerSummary> billers = new java.util.LinkedHashMap<>();
                    java.util.Map<String, java.util.Map<String, BillerSummary.ServiceSummary>> services = new java.util.HashMap<>();
                    while (rs.next()) {
                        String code = rs.getString("code");
                        billers.putIfAbsent(code, new BillerSummary(code, rs.getString("name"),
                                rs.getString("protocol"), rs.getBoolean("is_active"), new java.util.ArrayList<>()));
                        String serviceName = rs.getString("service_name");
                        if (serviceName == null) continue;
                        String key = code + "|" + serviceName;
                        var fields = new java.util.ArrayList<BillerSummary.InputField>();
                        var found = rs.getString("field_name");
                        if (found != null) fields.add(new BillerSummary.InputField(found, rs.getString("label"), rs.getBoolean("is_required")));
                        var existing = services.computeIfAbsent(code, ignored -> new java.util.LinkedHashMap<>())
                                .get(serviceName);
                        if (existing == null) {
                            services.get(code).put(serviceName, new BillerSummary.ServiceSummary(serviceName,
                                    rs.getString("service_type"), rs.getBigDecimal("min_amount").toPlainString(),
                                    rs.getBigDecimal("max_amount").toPlainString(), fields));
                        } else if (found != null) {
                            existing.requiredInputFields().add(fields.getFirst());
                        }
                    }
                    services.forEach((code, grouped) -> billers.get(code).services().addAll(grouped.values()));
                    return List.copyOf(billers.values());
                });
    }
}
