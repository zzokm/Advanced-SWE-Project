package com.paylink.config;

/** The caller of the current request, as declared by the X-Actor-Id and X-Actor-Role headers. */
public record Actor(String id, Role role) {}
