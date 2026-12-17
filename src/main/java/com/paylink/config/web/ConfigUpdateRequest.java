package com.paylink.config.web;

/** Body of a configuration change. Both fields are required. */
public record ConfigUpdateRequest(String value, String reason) {}
