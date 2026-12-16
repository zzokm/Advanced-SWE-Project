package com.paylink.config.runtime;

/** The key is not editable, the value does not fit its key, or the reason is missing. */
public class InvalidConfigException extends RuntimeException {

    public InvalidConfigException(String message) {
        super(message);
    }
}
