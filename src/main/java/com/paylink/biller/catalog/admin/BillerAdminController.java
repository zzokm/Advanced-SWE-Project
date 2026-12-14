package com.paylink.biller.catalog.admin;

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
 * Admin CRUD for the biller catalog (FR-6).
 *
 * <p>{@code X-Admin-Id} is audit attribution supplied by the caller, not authentication. Add the
 * agreed authorization mechanism before exposing these routes outside the trusted development
 * environment.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class BillerAdminController {

    private final BillerAdministrationService billers;

    public BillerAdminController(BillerAdministrationService billers) {
        this.billers = billers;
    }

    @PostMapping("/billers")
    @ResponseStatus(HttpStatus.CREATED)
    public BillerAdminView createBiller(
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody CreateBillerRequest request) {
        return billers.createBiller(request, adminId, reason);
    }

    @PutMapping("/billers/{billerId}")
    public BillerAdminView updateBiller(
            @PathVariable UUID billerId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody UpdateBillerRequest request) {
        return billers.updateBiller(billerId, request, adminId, reason);
    }

    @DeleteMapping("/billers/{billerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableBiller(
            @PathVariable UUID billerId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason) {
        billers.disableBiller(billerId, adminId, reason);
    }

    @PostMapping("/billers/{billerId}/enable")
    public BillerAdminView enableBiller(
            @PathVariable UUID billerId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason) {
        return billers.enableBiller(billerId, adminId, reason);
    }

    @PostMapping("/billers/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceAdminView createService(
            @PathVariable UUID billerId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody ServiceAdminRequest request) {
        return billers.createService(billerId, request, adminId, reason);
    }

    @PutMapping("/services/{serviceId}")
    public ServiceAdminView updateService(
            @PathVariable UUID serviceId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason,
            @Valid @RequestBody ServiceAdminRequest request) {
        return billers.updateService(serviceId, request, adminId, reason);
    }

    @DeleteMapping("/services/{serviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableService(
            @PathVariable UUID serviceId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason) {
        billers.disableService(serviceId, adminId, reason);
    }

    @PostMapping("/services/{serviceId}/enable")
    public ServiceAdminView enableService(
            @PathVariable UUID serviceId,
            @RequestHeader("X-Admin-Id") String adminId,
            @RequestHeader("X-Reason") String reason) {
        return billers.enableService(serviceId, adminId, reason);
    }
}
