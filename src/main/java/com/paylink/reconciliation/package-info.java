/**
 * Reconciliation module (owner: Member D).
 *
 * <p>Imports biller settlement files and reports differences against PayLink payments (FR-26).
 * Contract: settlement-file-contract.md. Owns the tables {@code settlement_files}, {@code
 * reconciliation_reports} and {@code reconciliation_items} (ADR-003). Reads payments only through
 * the Payment module's public interface.
 */
package com.paylink.reconciliation;
