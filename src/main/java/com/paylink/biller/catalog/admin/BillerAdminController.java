package com.paylink.biller.catalog.admin;

import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin CRUD for the biller catalog (FR-6). Admin only (ADR-005).
 *
 * <p>Requires {@code X-Actor-Id} and {@code X-Actor-Role: ADMIN} via {@link RequiresRole}. Optional
 * legacy {@code X-Admin-Id} must match {@code X-Actor-Id} if supplied.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiresRole(Role.ADMIN)
@Tag(name = "Admin", description = "Runtime configuration and reports. Admin only.")
public class BillerAdminController {

    private final BillerAdministrationService billers;

    public BillerAdminController(BillerAdministrationService billers) {
        this.billers = billers;
    }

    @PostMapping("/billers")
    @ResponseStatus(HttpStatus.CREATED)
    public BillerAdminView createBiller(
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody CreateBillerRequest request) {
        return billers.createBiller(request, requireConsistentAdmin(adminId).id(), reason);
    }

    @PutMapping("/billers/{billerId}")
    public BillerAdminView updateBiller(
            @PathVariable UUID billerId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody UpdateBillerRequest request) {
        return billers.updateBiller(billerId, request, requireConsistentAdmin(adminId).id(), reason);
    }

    @DeleteMapping("/billers/{billerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableBiller(
            @PathVariable UUID billerId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason) {
        billers.disableBiller(billerId, requireConsistentAdmin(adminId).id(), reason);
    }

    @PostMapping("/billers/{billerId}/enable")
    public BillerAdminView enableBiller(
            @PathVariable UUID billerId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason) {
        return billers.enableBiller(billerId, requireConsistentAdmin(adminId).id(), reason);
    }

    @PostMapping("/billers/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceAdminView createService(
            @PathVariable UUID billerId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody ServiceAdminRequest request) {
        return billers.createService(
                billerId, request, requireConsistentAdmin(adminId).id(), reason);
    }

    @PutMapping("/services/{serviceId}")
    public ServiceAdminView updateService(
            @PathVariable UUID serviceId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody ServiceAdminRequest request) {
        return billers.updateService(
                serviceId, request, requireConsistentAdmin(adminId).id(), reason);
    }

    @DeleteMapping("/services/{serviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableService(
            @PathVariable UUID serviceId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason) {
        billers.disableService(serviceId, requireConsistentAdmin(adminId).id(), reason);
    }

    @PostMapping("/services/{serviceId}/enable")
    public ServiceAdminView enableService(
            @PathVariable UUID serviceId,
            @RequestHeader(value = "X-Admin-Id", required = false) String adminId,
            @RequestHeader("X-Reason") String reason) {
        return billers.enableService(serviceId, requireConsistentAdmin(adminId).id(), reason);
    }

    private static Actor requireConsistentAdmin(String adminId) {
        Actor actor =
                ActorContext.current()
                        .orElseThrow(() -> new IllegalStateException("Missing actor context"));
        if (adminId != null && !adminId.isBlank() && !adminId.trim().equals(actor.id())) {
            throw new IllegalArgumentException("X-Admin-Id does not match X-Actor-Id");
        }
        return actor;
    }
}
