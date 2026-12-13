package com.paylink.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Reads the actor headers and enforces {@link RequiresRole} (ADR-005). This checks roles, it does
 * not authenticate callers: the headers are trusted.
 */
@Component
public class RoleCheckInterceptor implements HandlerInterceptor {

    public static final String ACTOR_ID_HEADER = "X-Actor-Id";
    public static final String ACTOR_ROLE_HEADER = "X-Actor-Role";

    /** audit_log.actor_id is VARCHAR(100). */
    private static final int MAX_ACTOR_ID_LENGTH = 100;

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        Optional<Actor> actor = readActor(request);
        actor.ifPresent(ActorContext::set);

        RequiresRole required = requiredRole(handler);
        if (required == null) {
            return true;
        }
        if (actor.isEmpty()) {
            return reject(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "X-Actor-Id and a valid X-Actor-Role header are required");
        }
        if (!Arrays.asList(required.value()).contains(actor.get().role())) {
            return reject(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "FORBIDDEN",
                    "Role " + actor.get().role() + " is not allowed for this endpoint");
        }
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex) {
        ActorContext.clear();
    }

    private static Optional<Actor> readActor(HttpServletRequest request) {
        String id = request.getHeader(ACTOR_ID_HEADER);
        String role = request.getHeader(ACTOR_ROLE_HEADER);
        if (id == null || id.isBlank() || role == null || role.isBlank()) {
            return Optional.empty();
        }
        String trimmedId = id.trim();
        if (trimmedId.length() > MAX_ACTOR_ID_LENGTH) {
            return Optional.empty();
        }
        try {
            return Optional.of(
                    new Actor(trimmedId, Role.valueOf(role.trim().toUpperCase(Locale.ROOT))));
        } catch (IllegalArgumentException unknownRole) {
            return Optional.empty();
        }
    }

    private static RequiresRole requiredRole(Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return null;
        }
        RequiresRole onMethod = method.getMethodAnnotation(RequiresRole.class);
        if (onMethod != null) {
            return onMethod;
        }
        return AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresRole.class);
    }

    private static boolean reject(
            HttpServletResponse response, int status, String code, String message)
            throws IOException {
        // afterCompletion is not called when preHandle returns false, so clear here.
        ActorContext.clear();
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message + "\"}");
        return false;
    }
}
