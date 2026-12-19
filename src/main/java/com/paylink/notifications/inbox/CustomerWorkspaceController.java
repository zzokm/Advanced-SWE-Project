package com.paylink.notifications.inbox;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.persistence.PaymentTransitionRepository;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.support.refund.CompletedPaymentRefundRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Tag(name = "Customer workspace")
@SecurityScheme(name = "workspaceBearer", type = SecuritySchemeType.HTTP, scheme = "bearer")
@SecurityRequirement(name = "workspaceBearer")
@RequestMapping("/api/v1")
public class CustomerWorkspaceController {
    private final WorkspaceSessions sessions;
    private final NotificationMessageRepository messages;
    private final PaymentRepositoryPort payments;
    private final PaymentTransitionRepository transitions;
    private final BillerCatalogService catalog;
    private final CompletedPaymentRefundRepository refunds;

    public CustomerWorkspaceController(WorkspaceSessions sessions, NotificationMessageRepository messages,
            PaymentRepositoryPort payments, PaymentTransitionRepository transitions, BillerCatalogService catalog, CompletedPaymentRefundRepository refunds) {
        this.sessions = sessions;
        this.messages = messages;
        this.payments = payments;
        this.transitions = transitions;
        this.catalog = catalog;
        this.refunds = refunds;
    }

    public record InboxItem(UUID id, UUID paymentId, String eventName, String body,
            String status, Instant createdAt, Instant readAt) {}
    public record Inbox(List<InboxItem> items, long unread, boolean hasMore) {}
    public record ReadState(@NotNull Boolean read) {}
    public record Step(String state, OffsetDateTime at) {}
    public record Details(UUID paymentId, String reference, String biller, BigDecimal billAmount,
            BigDecimal feeAmount, BigDecimal totalAmount, String status, String failureCode,
            String failureReason, String billerReference, String accountLabel, OffsetDateTime createdAt, List<Step> history) {}

    @Operation(summary = "List the current customer notification inbox", description = "Returns 20 push messages per page and the total unread count.")
    @GetMapping("/workspace/inbox")
    @Transactional(readOnly = true)
    public Inbox inbox(@RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "unread") String tab) {
        UUID customer = sessions.customer(authorization);
        if (page < 0 || page > 10000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var paging = PageRequest.of(page, 20);
        var result = switch (tab) {
            case "unread" -> messages.findByCustomerIdAndChannelAndReadAtIsNullOrderByCreatedAtDesc(customer, NotificationChannel.PUSH, paging);
            case "read" -> messages.findByCustomerIdAndChannelAndReadAtIsNotNullOrderByCreatedAtDesc(customer, NotificationChannel.PUSH, paging);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        };
        return new Inbox(result.getContent().stream().map(CustomerWorkspaceController::item).toList(),
                messages.countByCustomerIdAndChannelAndReadAtIsNull(customer, NotificationChannel.PUSH),
                result.hasNext());
    }

    public record ReadAllResult(int updated) {}

    @Operation(summary = "Mark all customer notifications read")
    @PostMapping("/workspace/inbox/read-all")
    @Transactional
    public ReadAllResult readAll(@RequestHeader(value = "Authorization", required = false) String authorization) {
        UUID customer = sessions.customer(authorization);
        return new ReadAllResult(messages.markAllRead(customer, NotificationChannel.PUSH, Instant.now()));
    }

    @Operation(summary = "Set a customer notification read state")
    @PostMapping("/workspace/inbox/{id}/read")
    @Transactional
    public InboxItem read(@RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id, @Valid @RequestBody ReadState state) {
        UUID customer = sessions.customer(authorization);
        var message = messages.findByIdAndCustomerIdAndChannel(id, customer, NotificationChannel.PUSH)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        message.setReadAt(state.read() ? Instant.now() : null);
        return item(message);
    }

    @Operation(summary = "Get a customer payment breakdown and state history")
    @GetMapping("/workspace/payments/{id}")
    @Transactional(readOnly = true)
    public Details payment(@RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id) {
        UUID customer = sessions.customer(authorization);
        Payment p = payments.findById(id).filter(value -> value.getCustomerId().equals(customer))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return details(id, p);
    }

    @com.paylink.config.RequiresRole({com.paylink.config.Role.SUPPORT, com.paylink.config.Role.ADMIN})
    @GetMapping("/support/refunds/payments/{id}")
    @Transactional(readOnly = true)
    public Details supportPayment(@PathVariable UUID id) {
        Payment payment = payments.findById(id)
                .filter(value -> refunds.findByPaymentIdAndCustomerId(id, value.getCustomerId()).isPresent())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return details(id, payment);
    }

    private Details details(UUID id, Payment p) {
        var history = transitions.findByPaymentIdOrderByOccurredAtAsc(id);
        String code = p.getFailureCode();
        if (code == null && p.getStatus().name().equals("REJECTED")) {
            code = history.stream().map(t -> t.getReason())
                    .filter("INSUFFICIENT_FUNDS"::equals).findFirst().orElse(null);
        }
        String reason = code == null ? null : switch (code) {
            case "BILLER_REFUSED" -> "The biller declined this payment.";
            case "BILLER_TIMEOUT" -> "The biller has not confirmed this payment yet.";
            case "BILLER_ERROR", "INVALID_BILLER_RESPONSE" -> "The biller response could not be confirmed.";
            case "INSUFFICIENT_FUNDS" -> "Your available balance was insufficient.";
            case "DAILY_LIMIT_EXCEEDED" -> "This payment exceeded your daily limit.";
            default -> "The payment could not be completed. Check its status before trying again.";
        };
        return new Details(p.getId(), p.getReference(), catalog.findNameById(p.getBillerId()).orElse("Biller"),
                p.getBillAmount(), p.getFeeAmount(), p.getTotalAmount(), p.getStatus().name(), code, reason, p.getBillerExternalRef(),
                paymentTarget(p), p.getCreatedAt(), history.stream()
                        .map(t -> new Step(t.getToState().name(), t.getOccurredAt())).toList());
    }

    private static String paymentTarget(Payment p) {
        var input = p.getCustomerInput();
        if (input != null && !input.isEmpty()) {
            String meter = input.get("meterNumber");
            if (meter != null && !meter.isBlank()) return "Meter " + meter.trim();
            String account = input.get("accountNo");
            if (account != null && !account.isBlank()) return "Account " + account.trim();
            String mobile = input.get("mobileNumber");
            if (mobile != null && !mobile.isBlank()) return "Mobile top-up " + mobile.trim();
            for (var entry : input.entrySet()) {
                if (!"amount".equalsIgnoreCase(entry.getKey())
                        && entry.getValue() != null
                        && !entry.getValue().isBlank()) {
                    return entry.getValue().trim();
                }
            }
        }
        return null;
    }

    private static InboxItem item(NotificationMessageEntity message) {
        return new InboxItem(message.getId(), message.getPaymentId(), message.getEventName(),
                message.getBody(), message.getStatus().name(), message.getCreatedAt(), message.getReadAt());
    }
}
