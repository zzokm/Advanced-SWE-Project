package com.paylink.config.runtime;

/** An editable setting and the rule its value must follow. */
public record ConfigKeyInfo(String key, String type, String rule) {}
