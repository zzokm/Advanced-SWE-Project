package com.paylink.biller.catalog.admin;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Database-backed biller and service maintenance. Every write records its admin and reason. */
@Service
public class BillerAdministrationService {

    private final JdbcTemplate jdbc;

    public BillerAdministrationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public BillerAdminView createBiller(CreateBillerRequest request, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        String code = request.code().trim().toUpperCase(java.util.Locale.ROOT);
        UUID id =
                jdbc.queryForObject(
                        "insert into billers (code, name, protocol, is_active) values (?, ?, ?, true) returning id",
                        UUID.class,
                        code,
                        request.name().trim(),
                        request.protocol().trim().toUpperCase(java.util.Locale.ROOT));
        audit(adminId, "BILLER_CREATED", "BILLER", id, reason);
        return biller(id);
    }

    @Transactional
    public BillerAdminView updateBiller(
            UUID billerId, UpdateBillerRequest request, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        int changed =
                jdbc.update(
                        "update billers set name = ?, protocol = ?, updated_at = CURRENT_TIMESTAMP where id = ?",
                        request.name().trim(),
                        request.protocol().trim().toUpperCase(java.util.Locale.ROOT),
                        billerId);
        requireChanged(changed, "Biller not found: " + billerId);
        audit(adminId, "BILLER_UPDATED", "BILLER", billerId, reason);
        return biller(billerId);
    }

    @Transactional
    public void disableBiller(UUID billerId, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        int changed = jdbc.update("update billers set is_active = false where id = ?", billerId);
        requireChanged(changed, "Biller not found: " + billerId);
        audit(adminId, "BILLER_DISABLED", "BILLER", billerId, reason);
    }

    @Transactional
    public ServiceAdminView createService(
            UUID billerId, ServiceAdminRequest request, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        validateAmounts(request.minimumAmount(), request.maximumAmount());
        requireBiller(billerId);
        UUID serviceId =
                jdbc.queryForObject(
                        "insert into services (biller_id, name, service_type, min_amount, max_amount, is_active) "
                                + "values (?, ?, ?, ?, ?, true) returning id",
                        UUID.class,
                        billerId,
                        request.name().trim(),
                        request.serviceType().trim().toUpperCase(java.util.Locale.ROOT),
                        request.minimumAmount(),
                        request.maximumAmount());
        replaceInputFields(serviceId, request.inputFields());
        audit(adminId, "BILLER_SERVICE_CREATED", "SERVICE", serviceId, reason);
        return service(serviceId);
    }

    @Transactional
    public ServiceAdminView updateService(
            UUID serviceId, ServiceAdminRequest request, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        validateAmounts(request.minimumAmount(), request.maximumAmount());
        int changed =
                jdbc.update(
                        "update services set name = ?, service_type = ?, min_amount = ?, max_amount = ? "
                                + "where id = ?",
                        request.name().trim(),
                        request.serviceType().trim().toUpperCase(java.util.Locale.ROOT),
                        request.minimumAmount(),
                        request.maximumAmount(),
                        serviceId);
        requireChanged(changed, "Service not found: " + serviceId);
        replaceInputFields(serviceId, request.inputFields());
        audit(adminId, "BILLER_SERVICE_UPDATED", "SERVICE", serviceId, reason);
        return service(serviceId);
    }

    @Transactional
    public void disableService(UUID serviceId, String adminId, String reason) {
        requireAdminContext(adminId, reason);
        int changed = jdbc.update("update services set is_active = false where id = ?", serviceId);
        requireChanged(changed, "Service not found: " + serviceId);
        audit(adminId, "BILLER_SERVICE_DISABLED", "SERVICE", serviceId, reason);
    }

    private void replaceInputFields(
            UUID serviceId, List<ServiceAdminRequest.InputFieldRequest> fields) {
        java.util.Set<String> fieldNames = new java.util.HashSet<>();
        for (ServiceAdminRequest.InputFieldRequest field : fields) {
            if (!fieldNames.add(field.fieldName().trim())) {
                throw new IllegalArgumentException(
                        "Service input field names must be unique: " + field.fieldName());
            }
            if (field.validationRegex() != null && !field.validationRegex().isBlank()) {
                try {
                    java.util.regex.Pattern.compile(field.validationRegex());
                } catch (java.util.regex.PatternSyntaxException exception) {
                    throw new IllegalArgumentException(
                            "Invalid validationRegex for field: " + field.fieldName(), exception);
                }
            }
        }
        jdbc.update("delete from biller_input_fields where service_id = ?", serviceId);
        for (ServiceAdminRequest.InputFieldRequest field : fields) {
            jdbc.update(
                    "insert into biller_input_fields "
                            + "(service_id, field_name, label, field_type, is_required, validation_regex) "
                            + "values (?, ?, ?, ?, ?, ?)",
                    serviceId,
                    field.fieldName().trim(),
                    field.label().trim(),
                    field.fieldType().trim().toUpperCase(java.util.Locale.ROOT),
                    field.required(),
                    blankToNull(field.validationRegex()));
        }
    }

    private BillerAdminView biller(UUID id) {
        return jdbc.queryForObject(
                "select id, code, name, protocol, is_active from billers where id = ?",
                (rs, row) ->
                        new BillerAdminView(
                                rs.getObject("id", UUID.class),
                                rs.getString("code"),
                                rs.getString("name"),
                                rs.getString("protocol"),
                                rs.getBoolean("is_active")),
                id);
    }

    private ServiceAdminView service(UUID id) {
        return jdbc.queryForObject(
                "select id, biller_id, name, service_type, min_amount, max_amount, is_active "
                        + "from services where id = ?",
                (rs, row) ->
                        new ServiceAdminView(
                                rs.getObject("id", UUID.class),
                                rs.getObject("biller_id", UUID.class),
                                rs.getString("name"),
                                rs.getString("service_type"),
                                rs.getBigDecimal("min_amount").toPlainString(),
                                rs.getBigDecimal("max_amount").toPlainString(),
                                rs.getBoolean("is_active")),
                id);
    }

    private void requireBiller(UUID billerId) {
        Integer count = jdbc.queryForObject("select count(*) from billers where id = ?", Integer.class, billerId);
        if (count == null || count == 0) {
            throw new CatalogEntityNotFoundException("Biller not found: " + billerId);
        }
    }

    private void audit(String adminId, String action, String entityType, UUID entityId, String reason) {
        jdbc.update(
                "insert into audit_log (actor_type, actor_id, action, entity_type, entity_id, reason) "
                        + "values ('ADMIN', ?, ?, ?, ?, ?)",
                adminId.trim(),
                action,
                entityType,
                entityId,
                reason.trim());
    }

    private void requireAdminContext(String adminId, String reason) {
        if (adminId == null || adminId.isBlank()) {
            throw new IllegalArgumentException("X-Admin-Id is required");
        }
        if (adminId.trim().length() > 100) {
            throw new IllegalArgumentException("X-Admin-Id must be at most 100 characters");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("X-Reason is required for audit history");
        }
        if (reason.trim().length() > 255) {
            throw new IllegalArgumentException("X-Reason must be at most 255 characters");
        }
    }

    private void validateAmounts(BigDecimal minimum, BigDecimal maximum) {
        if (minimum == null
                || maximum == null
                || minimum.signum() <= 0
                || maximum.compareTo(minimum) < 0
                || minimum.scale() > 2
                || maximum.scale() > 2) {
            throw new IllegalArgumentException("Service amount range must be positive and maximum >= minimum");
        }
    }

    private void requireChanged(int changed, String message) {
        if (changed == 0) {
            throw new CatalogEntityNotFoundException(message);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
