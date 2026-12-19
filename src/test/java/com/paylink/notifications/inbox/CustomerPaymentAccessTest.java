package com.paylink.notifications.inbox;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.persistence.PaymentTransitionRepository;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CustomerPaymentAccessTest {
    @Test
    void anotherCustomersPaymentIsHidden() {
        UUID customer = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        WorkspaceSessions sessions = mock(WorkspaceSessions.class);
        PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
        Payment payment = mock(Payment.class);
        when(sessions.customer("Bearer token")).thenReturn(customer);
        when(payment.getCustomerId()).thenReturn(UUID.randomUUID());
        when(payments.findById(paymentId)).thenReturn(Optional.of(payment));
        var controller = new CustomerWorkspaceController(sessions, mock(NotificationMessageRepository.class),
                payments, mock(PaymentTransitionRepository.class), mock(BillerCatalogService.class), mock(com.paylink.support.refund.CompletedPaymentRefundRepository.class));
        assertThatThrownBy(() -> controller.payment("Bearer token", paymentId))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getStatusCode().value()).isEqualTo(404));
    }
}
