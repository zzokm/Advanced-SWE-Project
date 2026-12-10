package com.paylink.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PaymentStateMachineTest {

    @Test
    void allowsOnlySection25Transitions() {
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.INITIATED, PaymentStatus.FUNDS_HELD)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.INITIATED, PaymentStatus.REJECTED)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.FUNDS_HELD, PaymentStatus.SENT_TO_BILLER)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.SENT_TO_BILLER, PaymentStatus.COMPLETED)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.SENT_TO_BILLER, PaymentStatus.FAILED)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.SENT_TO_BILLER, PaymentStatus.UNKNOWN)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.UNKNOWN, PaymentStatus.COMPLETED)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.UNKNOWN, PaymentStatus.FAILED)).isTrue();
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.FAILED, PaymentStatus.REFUNDED)).isTrue();
    }

    @Test
    void unknownCannotBeRefundedDirectly() {
        assertThat(PaymentStateMachine.canTransition(PaymentStatus.UNKNOWN, PaymentStatus.REFUNDED)).isFalse();
        assertThatThrownBy(() -> PaymentStateMachine.transition(PaymentStatus.UNKNOWN, PaymentStatus.REFUNDED, "bad"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void terminalStatesHaveNoOutgoingTransitions() {
        assertThat(PaymentStateMachine.allowedFrom(PaymentStatus.COMPLETED)).isEmpty();
        assertThat(PaymentStateMachine.allowedFrom(PaymentStatus.REJECTED)).isEmpty();
        assertThat(PaymentStateMachine.allowedFrom(PaymentStatus.REFUNDED)).isEmpty();
    }
}
