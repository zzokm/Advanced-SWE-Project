package com.paylink.payment.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.audit.api.AuditPort;
import com.paylink.common.events.EventPublisher;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.PaymentCompletionListener;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentServiceAgentValidationTest {

    @Test
    void paymentThroughAnUnknownAgentIsRefusedBeforeAnythingIsStoredOrHeld() {
        PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
        WalletOperations wallet = mock(WalletOperations.class);
        PaymentService service =
                new PaymentService(
                        payments,
                        wallet,
                        mock(FraudCheckPort.class),
                        mock(FeeCalculationPort.class),
                        mock(BillerGatewayPort.class),
                        mock(BillInquiryPort.class),
                        mock(PaymentLimitPort.class),
                        Clock.systemUTC(),
                        mock(EventPublisher.class),
                        mock(AuditPort.class),
                        mock(PaymentCompletionListener.class),
                        agentId -> false);
        PaymentCommand command = mock(PaymentCommand.class);
        UUID agentId = UUID.randomUUID();
        when(command.customerId()).thenReturn(UUID.randomUUID());
        when(command.walletId()).thenReturn(UUID.randomUUID());
        when(command.billerId()).thenReturn(UUID.randomUUID());
        when(command.serviceId()).thenReturn(UUID.randomUUID());
        when(command.idempotencyKey()).thenReturn("key-1");
        when(command.billAmount()).thenReturn(new BigDecimal("350.00"));
        when(command.agentId()).thenReturn(agentId);

        assertThatThrownBy(() -> service.initiate(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown agent");

        verify(payments, never()).save(any());
        verifyNoInteractions(wallet);
    }
}
