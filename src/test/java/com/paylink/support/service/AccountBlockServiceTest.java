package com.paylink.support.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.audit.api.AuditHistoryPort;
import com.paylink.audit.api.AuditView;
import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.Role;
import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.support.domain.AccountStatusConflictException;
import com.paylink.support.domain.InvalidSupportRequestException;
import com.paylink.support.port.AccountBlockPort;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** FR-21: block and unblock with a reason, no duplicate changes, always audited. */
@SpringBootTest
class AccountBlockServiceTest {

    @Autowired AccountBlockService accounts;
    @Autowired AccountBlockPort blocks;
    @Autowired AuditHistoryPort audit;
    @Autowired CustomerRepository customers;
    @Autowired AccountBlockRepository blockRepository;

    @AfterEach
    void clearActor() {
        ActorContext.clear();
    }

    /** FR-21: the real adapter only accepts customers that exist. */
    private UUID knownCustomer() {
        return customers
                .save(new CustomerEntity("Support Test", UUID.randomUUID().toString(), null))
                .getId();
    }

    @Test
    @DisplayName("Blocking with a reason blocks the account and audits who did it and why")
    void blockWithReason() {
        UUID customerId = knownCustomer();
        ActorContext.set(new Actor("support-7", Role.SUPPORT));

        AccountStatusView status = accounts.block(customerId, "  suspected fraud ");

        assertThat(status.status()).isEqualTo("BLOCKED");
        assertThat(blocks.isBlocked(customerId)).isTrue();
        AuditView record = audit.historyOf(customerId).get(0);
        assertThat(record.action()).isEqualTo("ACCOUNT_BLOCKED");
        assertThat(record.actorId()).isEqualTo("support-7");
        assertThat(record.actorType()).isEqualTo("SUPPORT");
        assertThat(record.reason()).isEqualTo("suspected fraud");
    }

    @Test
    @DisplayName("A block without a reason is rejected and nothing changes")
    void blockWithoutReason() {
        UUID customerId = knownCustomer();

        assertThatThrownBy(() -> accounts.block(customerId, "  "))
                .isInstanceOf(InvalidSupportRequestException.class);
        assertThatThrownBy(() -> accounts.block(customerId, null))
                .isInstanceOf(InvalidSupportRequestException.class);

        assertThat(blocks.isBlocked(customerId)).isFalse();
        assertThat(audit.historyOf(customerId)).isEmpty();
    }

    @Test
    @DisplayName("Blocking an account that is already blocked is a conflict with no second record")
    void blockTwice() {
        UUID customerId = knownCustomer();
        accounts.block(customerId, "fraud");

        assertThatThrownBy(() -> accounts.block(customerId, "again"))
                .isInstanceOf(AccountStatusConflictException.class);

        assertThat(audit.historyOf(customerId)).hasSize(1);
    }

    @Test
    @DisplayName("Unblocking restores the account and is audited")
    void unblock() {
        UUID customerId = knownCustomer();
        accounts.block(customerId, "fraud");
        ActorContext.set(new Actor("admin-1", Role.ADMIN));

        AccountStatusView status = accounts.unblock(customerId, null);

        assertThat(status.status()).isEqualTo("ACTIVE");
        assertThat(blocks.isBlocked(customerId)).isFalse();
        List<AuditView> records = audit.historyOf(customerId);
        assertThat(records).extracting(AuditView::action).containsExactly("ACCOUNT_BLOCKED", "ACCOUNT_UNBLOCKED");
        assertThat(records.get(1).actorId()).isEqualTo("admin-1");
    }

    @Test
    @DisplayName("An unknown customer is refused by the real block adapter")
    void unknownCustomerIsRefused() {
        UUID customerId = UUID.randomUUID();

        assertThatThrownBy(() -> blocks.isBlocked(customerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown customer");
        assertThatThrownBy(() -> blocks.block(customerId, "fraud"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown customer");
        assertThatThrownBy(() -> blocks.unblock(customerId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown customer");
    }

    @Test
    @DisplayName("Unblocking an account that is already active is a conflict")
    void unblockActiveAccount() {
        UUID customerId = knownCustomer();

        assertThatThrownBy(() -> accounts.unblock(customerId, null))
                .isInstanceOf(AccountStatusConflictException.class);

        assertThat(audit.historyOf(customerId)).isEmpty();
    }

    @Test
    @DisplayName("An expired velocity block is not treated as active and allows support to block")
    void expiredVelocityBlockIsNotActive() {
        UUID customerId = knownCustomer();
        blockRepository.save(
                new AccountBlockEntity(
                        customerId,
                        OffsetDateTime.now().minusMinutes(5),
                        "More than 5 payments in 60 seconds (FR-19)"));

        assertThat(blocks.isBlocked(customerId)).isFalse();

        AccountStatusView status = accounts.block(customerId, "support review");
        assertThat(status.status()).isEqualTo("BLOCKED");
        assertThat(blocks.isBlocked(customerId)).isTrue();
    }
}
