package com.paylink.config.runtime;

/** A reset was asked for a key that has no runtime value. */
public class ConfigOverrideNotFoundException extends RuntimeException {

    public ConfigOverrideNotFoundException(String key) {
        super("No runtime value is set for " + key);
    }
}
