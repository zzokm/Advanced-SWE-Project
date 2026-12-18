package com.paylink.notifications.inbox;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Opaque, expiring workspace credentials. Only a hash is stored. */
@Service
public class WorkspaceSessions {
    private final WorkspaceSessionRepository sessions;
    private final SecureRandom random = new SecureRandom();

    public WorkspaceSessions(WorkspaceSessionRepository sessions) {
        this.sessions = sessions;
    }

    public String issue(UUID customerId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.save(new WorkspaceSession(hash(token), customerId, Instant.now().plus(30, ChronoUnit.DAYS)));
        return token;
    }

    public UUID customer(String authorization) {
        if (authorization == null || !authorization.matches("Bearer [A-Za-z0-9_-]{43}")) {
            throw unauthorized();
        }
        return sessions.findById(hash(authorization.substring(7)))
                .filter(session -> session.getExpiresAt().isAfter(Instant.now()))
                .map(WorkspaceSession::getCustomerId)
                .orElseThrow(WorkspaceSessions::unauthorized);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Workspace session required");
    }
}
