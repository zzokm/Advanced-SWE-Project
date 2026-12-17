package com.paylink.reconciliation.service;

import com.paylink.reconciliation.domain.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.SettlementRow;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Reads a settlement file as defined in settlement-file-contract.md: a header row and one row per
 * payment the biller received. Any problem rejects the whole file.
 */
@Component
public class SettlementCsvParser {

    static final List<String> HEADER =
            List.of("payment_reference", "biller_reference", "amount", "paid_at");

    private static final Pattern AMOUNT = Pattern.compile("\\d+\\.\\d{2}");
    private static final int MAX_REFERENCE_LENGTH = 100;

    public List<SettlementRow> parse(String content) {
        if (content == null || content.isBlank()) {
            throw invalid("The settlement file is empty");
        }
        String text = content.startsWith("\uFEFF") ? content.substring(1) : content;
        List<String> lines = text.lines().toList();

        int headerIndex = firstNonBlank(lines);
        if (!HEADER.equals(split(lines.get(headerIndex)))) {
            throw invalid(
                    "Line " + (headerIndex + 1) + ": expected the header " + String.join(",", HEADER));
        }

        List<SettlementRow> rows = new ArrayList<>();
        Set<String> references = new HashSet<>();
        for (int index = headerIndex + 1; index < lines.size(); index++) {
            if (lines.get(index).isBlank()) {
                continue;
            }
            SettlementRow row = parseRow(lines.get(index), index + 1);
            if (!references.add(row.paymentReference())) {
                throw invalid(
                        "Line " + (index + 1) + ": duplicate payment_reference " + row.paymentReference());
            }
            rows.add(row);
        }
        if (rows.isEmpty()) {
            throw invalid("The settlement file has no payment rows");
        }
        return List.copyOf(rows);
    }

    private static int firstNonBlank(List<String> lines) {
        for (int index = 0; index < lines.size(); index++) {
            if (!lines.get(index).isBlank()) {
                return index;
            }
        }
        throw invalid("The settlement file is empty");
    }

    private static SettlementRow parseRow(String line, int lineNumber) {
        List<String> columns = split(line);
        if (columns.size() != HEADER.size()) {
            throw invalid(
                    "Line " + lineNumber + ": expected " + HEADER.size() + " columns but found "
                            + columns.size());
        }
        String reference = columns.get(0);
        String billerReference = columns.get(1);
        String amount = columns.get(2);
        String paidAt = columns.get(3);

        if (reference.isEmpty() || reference.length() > MAX_REFERENCE_LENGTH) {
            throw invalid("Line " + lineNumber + ": payment_reference is missing or too long");
        }
        if (billerReference.isEmpty() || billerReference.length() > MAX_REFERENCE_LENGTH) {
            throw invalid("Line " + lineNumber + ": biller_reference is missing or too long");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw invalid(
                    "Line " + lineNumber + ": amount must be a decimal with 2 places, found " + amount);
        }
        OffsetDateTime time;
        try {
            time = OffsetDateTime.parse(paidAt);
        } catch (DateTimeParseException notATimestamp) {
            throw invalid(
                    "Line " + lineNumber + ": paid_at must be ISO-8601 with an offset, found " + paidAt);
        }
        return new SettlementRow(reference, billerReference, new BigDecimal(amount), time);
    }

    private static List<String> split(String line) {
        return Arrays.stream(line.split(",", -1)).map(String::trim).toList();
    }

    private static InvalidSettlementFileException invalid(String message) {
        return new InvalidSettlementFileException(message);
    }
}
