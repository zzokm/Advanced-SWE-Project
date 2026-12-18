package com.paylink.notifications.inbox;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CustomerWorkspaceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired WorkspaceSessions sessions;
    @Autowired NotificationMessageRepository messages;

    @Test
    void inboxIsScopedAndReadStatePersists() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        String token = sessions.issue(owner);
        String otherToken = sessions.issue(other);
        var message = messages.saveAndFlush(new NotificationMessageEntity(
                UUID.randomUUID(), "payment.completed", UUID.randomUUID(), owner,
                NotificationChannel.PUSH, "completed", owner.toString(), "Payment completed."));
        mvc.perform(get("/api/v1/workspace/inbox")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/workspace/inbox").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.unread").value(0));
        mvc.perform(post("/api/v1/workspace/inbox/{id}/read", message.getId())
                .header("Authorization", "Bearer " + otherToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"read\":true}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/workspace/inbox/{id}/read", message.getId())
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"read\":true}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.readAt").isNotEmpty());
        mvc.perform(get("/api/v1/workspace/inbox").param("tab", "read").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.unread").value(0));
        mvc.perform(post("/api/v1/workspace/inbox/{id}/read", message.getId())
                .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"read\":false}")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/workspace/inbox").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.unread").value(1));
        mvc.perform(post("/api/v1/workspace/inbox/read-all").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(0));
        mvc.perform(post("/api/v1/workspace/inbox/read-all").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(1));
    }
}
