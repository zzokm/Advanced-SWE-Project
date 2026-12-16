package com.paylink.config.runtime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The settings an admin may change at runtime (FR-24) and how each value is checked. The names
 * match the configuration files without the {@code paylink.} prefix. Anything else is refused.
 */
public final class ConfigKeys {

    private static final Pattern MONEY = Pattern.compile("\\d+(\\.\\d{1,2})?");
    private static final Pattern RATE = Pattern.compile("[01](\\.\\d{1,4})?");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[1-9]\\d{0,5}");

    private record Rule(Pattern key, ConfigKind kind, String display) {}

    private static final List<Rule> RULES =
            List.of(
                    exact("fees.electricity", ConfigKind.MONEY),
                    exact("fees.water", ConfigKind.MONEY),
                    exact("fees.mobile.rate", ConfigKind.RATE),
                    exact("fees.mobile.minimum", ConfigKind.MONEY),
                    exact("fees.internet.threshold", ConfigKind.MONEY),
                    exact("fees.internet.low", ConfigKind.MONEY),
                    exact("fees.internet.high", ConfigKind.MONEY),
                    exact("fees.commission-rate", ConfigKind.RATE),
                    exact("limits.single-min", ConfigKind.MONEY),
                    exact("limits.single-max", ConfigKind.MONEY),
                    exact("limits.basic-daily", ConfigKind.MONEY),
                    exact("limits.verified-daily", ConfigKind.MONEY),
                    exact("fraud.velocity.max-payments", ConfigKind.WHOLE_NUMBER),
                    exact("fraud.velocity.window-seconds", ConfigKind.WHOLE_NUMBER),
                    exact("fraud.velocity.block-minutes", ConfigKind.WHOLE_NUMBER),
                    new Rule(
                            Pattern.compile("promotions\\.[A-Z0-9_-]{1,50}\\.(start|end)"),
                            ConfigKind.DATE,
                            "promotions.<BILLER_CODE>.start and promotions.<BILLER_CODE>.end"));

    private ConfigKeys() {}

    private static Rule exact(String key, ConfigKind kind) {
        return new Rule(Pattern.compile(Pattern.quote(key)), kind, key);
    }

    /** Checks the key and the value and returns the value in the form that is stored. */
    public static String normalize(String key, String value) {
        ConfigKind kind =
                RULES.stream()
                        .filter(rule -> key != null && rule.key().matcher(key).matches())
                        .map(Rule::kind)
                        .findFirst()
                        .orElseThrow(
                                () -> new InvalidConfigException("This setting cannot be changed: " + key));
        if (value == null || value.isBlank()) {
            throw new InvalidConfigException("A value is required for " + key);
        }
        String text = value.trim();
        return switch (kind) {
            case MONEY -> money(key, text);
            case RATE -> rate(key, text);
            case WHOLE_NUMBER -> wholeNumber(key, text);
            case DATE -> date(key, text);
        };
    }

    public static List<ConfigKeyInfo> info() {
        return RULES.stream()
                .map(rule -> new ConfigKeyInfo(rule.display(), rule.kind().name(), describe(rule.kind())))
                .toList();
    }

    private static String describe(ConfigKind kind) {
        return switch (kind) {
            case MONEY -> "amount in EGP, 0 or more, up to 2 decimals";
            case RATE -> "between 0 and 1, up to 4 decimals";
            case WHOLE_NUMBER -> "whole number of 1 or more";
            case DATE -> "date as yyyy-MM-dd";
        };
    }

    private static String money(String key, String text) {
        if (!MONEY.matcher(text).matches()) {
            throw new InvalidConfigException(key + " must be an amount with up to 2 decimals");
        }
        return new BigDecimal(text).setScale(2).toPlainString();
    }

    private static String rate(String key, String text) {
        if (!RATE.matcher(text).matches() || new BigDecimal(text).compareTo(BigDecimal.ONE) > 0) {
            throw new InvalidConfigException(key + " must be a rate between 0 and 1");
        }
        return new BigDecimal(text).toPlainString();
    }

    private static String wholeNumber(String key, String text) {
        if (!WHOLE_NUMBER.matcher(text).matches()) {
            throw new InvalidConfigException(key + " must be a whole number of 1 or more");
        }
        return text;
    }

    private static String date(String key, String text) {
        try {
            return LocalDate.parse(text).toString();
        } catch (DateTimeParseException notADate) {
            throw new InvalidConfigException(key + " must be a date as yyyy-MM-dd");
        }
    }
}
