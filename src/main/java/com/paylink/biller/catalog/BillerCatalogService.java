package com.paylink.biller.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;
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

    /** Returns the normalized routing code for status checks, including inactive billers. */
    public Optional<String> findCodeById(UUID billerId) {
        return jdbc.query("select code from billers where id = ?", rs ->
                rs.next() ? Optional.of(rs.getString("code")) : Optional.empty(), billerId);
    }

    /** Returns active service metadata needed to validate and route a biller request. */
    public Optional<BillerServiceDetails> findActiveService(UUID billerId, UUID serviceId) {
        return jdbc.query(
                "select b.id as biller_id, b.code as biller_code, b.is_active as biller_active, "
                        + "s.id as service_id, s.name as service_name, s.min_amount, s.max_amount, "
                        + "s.is_active as service_active, f.field_name, f.label, f.is_required, f.validation_regex "
                        + "from billers b join services s on s.biller_id = b.id "
                        + "left join biller_input_fields f on f.service_id = s.id "
                        + "where b.id = ? and s.id = ? order by f.field_name",
                rs -> {
                    BillerServiceDetails details = null;
                    java.util.ArrayList<ServiceInputField> fields = new java.util.ArrayList<>();
                    while (rs.next()) {
                        if (details == null) {
                            details = new BillerServiceDetails(
                                    rs.getObject("biller_id", UUID.class), rs.getString("biller_code"),
                                    rs.getObject("service_id", UUID.class), rs.getString("service_name"),
                                    rs.getBoolean("biller_active") && rs.getBoolean("service_active"),
                                    rs.getBigDecimal("min_amount"), rs.getBigDecimal("max_amount"), fields);
                        }
                        String fieldName = rs.getString("field_name");
                        if (fieldName != null) {
                            fields.add(new ServiceInputField(fieldName, rs.getString("label"),
                                    rs.getBoolean("is_required"), rs.getString("validation_regex")));
                        }
                    }
                    if (details == null) return Optional.empty();
                    return Optional.of(new BillerServiceDetails(
                            details.billerId(), details.billerCode(), details.serviceId(), details.serviceName(),
                            details.active(), details.minimumAmount(), details.maximumAmount(), List.copyOf(fields)));
                },
                billerId,
                serviceId);
    }

    public record BillerServiceDetails(
            UUID billerId,
            String billerCode,
            UUID serviceId,
            String serviceName,
            boolean active,
            BigDecimal minimumAmount,
            BigDecimal maximumAmount,
            List<ServiceInputField> inputFields) {}

    public record ServiceInputField(String name, String label, boolean required, String validationRegex) {}

    public List<BillerSummary> listActive() {
        return jdbc.query("select b.id, b.code, b.name, b.protocol, b.is_active, s.id as service_id, s.name as service_name, "
                        + "s.service_type, s.min_amount, s.max_amount, f.field_name, f.label, f.is_required "
                        + "from billers b left join services s on s.biller_id=b.id and s.is_active=true "
                        + "left join biller_input_fields f on f.service_id=s.id "
                        + "where b.is_active=true order by b.code, s.name, f.field_name",
                rs -> {
                    java.util.Map<String, BillerSummary> billers = new java.util.LinkedHashMap<>();
                    java.util.Map<String, java.util.Map<String, BillerSummary.ServiceSummary>> services = new java.util.HashMap<>();
                    while (rs.next()) {
                        String code = rs.getString("code");
                        billers.putIfAbsent(code, new BillerSummary(rs.getObject("id", UUID.class), code, rs.getString("name"),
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
                            services.get(code).put(serviceName, new BillerSummary.ServiceSummary(
                                    rs.getObject("service_id", UUID.class), serviceName,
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
