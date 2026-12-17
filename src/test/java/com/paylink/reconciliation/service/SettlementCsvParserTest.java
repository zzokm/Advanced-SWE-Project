package com.paylink.reconciliation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.reconciliation.domain.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.SettlementRow;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The settlement file format of settlement-file-contract.md and FR-26, criterion 6. */
class SettlementCsvParserTest {

    private static final String HEADER = "payment_reference,biller_reference,amount,paid_at\n";
    private static final String ROW_1 = "PAY-1,ELEC-PAY-1,350.00,2026-12-12T14:03:11+02:00\n";
    private static final String ROW_2 = "PAY-2,ELEC-PAY-2,10.50,2026-12-12T15:40:02+02:00\n";

    private final SettlementCsvParser parser = new SettlementCsvParser();

    private void assertRejected(String content, String reasonPart) {
        assertThatThrownBy(() -> parser.parse(content))
                .isInstanceOf(InvalidSettlementFileException.class)
                .hasMessageContaining(reasonPart);
    }

    @Test
    @DisplayName("A valid file gives one row per payment with exact amounts")
    void validFile() {
        List<SettlementRow> rows = parser.parse(HEADER + ROW_1 + ROW_2);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).paymentReference()).isEqualTo("PAY-1");
        assertThat(rows.get(0).billerReference()).isEqualTo("ELEC-PAY-1");
        assertThat(rows.get(0).amount()).isEqualByComparingTo(new BigDecimal("350.00"));
        assertThat(rows.get(1).amount()).isEqualByComparingTo(new BigDecimal("10.50"));
        assertThat(rows.get(0).paidAt()).isNotNull();
    }

    @Test
    @DisplayName("Windows line endings, a byte order mark and blank lines are accepted")
    void toleratesLineEndingsBomAndBlankLines() {
        String content = "\uFEFF" + (HEADER + "\n" + ROW_1 + "\n" + ROW_2).replace("\n", "\r\n");

        assertThat(parser.parse(content)).hasSize(2);
    }

    @Test
    @DisplayName("An empty file is rejected")
    void emptyFile() {
        assertRejected("", "empty");
        assertRejected("  \n \n", "empty");
        assertRejected(null, "empty");
    }

    @Test
    @DisplayName("A file with only the header is rejected as empty")
    void headerOnly() {
        assertRejected(HEADER, "no payment rows");
    }

    @Test
    @DisplayName("A wrong header is rejected")
    void wrongHeader() {
        assertRejected("ref,amount\nPAY-1,350.00\n", "expected the header");
    }

    @Test
    @DisplayName("A row with a missing column is rejected and names its line")
    void missingColumn() {
        assertRejected(HEADER + ROW_1 + "PAY-2,ELEC-PAY-2,10.50\n", "Line 3");
    }

    @ParameterizedTest
    @ValueSource(strings = {"350", "350.5", "abc"})
    @DisplayName("An amount that is not a 2-place decimal is rejected")
    void badAmount(String amount) {
        assertRejected(
                HEADER + "PAY-1,ELEC-PAY-1," + amount + ",2026-12-12T14:03:11+02:00\n", "amount");
    }

    @Test
    @DisplayName("A paid_at without an offset is rejected")
    void badTimestamp() {
        assertRejected(HEADER + "PAY-1,ELEC-PAY-1,350.00,2026-12-12 14:03:11\n", "paid_at");
    }

    @Test
    @DisplayName("The same payment listed twice is rejected")
    void duplicateReference() {
        assertRejected(HEADER + ROW_1 + ROW_1, "duplicate payment_reference");
    }
}
