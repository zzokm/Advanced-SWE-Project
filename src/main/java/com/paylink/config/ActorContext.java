package com.paylink.config;

import java.util.Optional;

/**
 * Holds the actor of the request running on the current thread. Set by {@link
 * RoleCheckInterceptor} and read by the audit module.
 */
public final class ActorContext {

    private static final ThreadLocal<Actor> CURRENT = new ThreadLocal<>();

    private ActorContext() {}

    public static Optional<Actor> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static void set(Actor actor) {
        CURRENT.set(actor);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
