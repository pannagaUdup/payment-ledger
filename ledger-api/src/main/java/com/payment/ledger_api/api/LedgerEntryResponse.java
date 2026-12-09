package com.payment.ledger_api.api;

import com.payment.ledger_api.domain.LedgerEntry;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record LedgerEntryResponse(UUID entryId, UUID transactionId, String accountReference, String entryType,
                                  BigDecimal amount, String currency, OffsetDateTime createdAt) {
    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(entry.getId(), entry.getTransactionId(), entry.getAccountReference(),
                entry.getEntryType().name(), entry.getAmount(), entry.getCurrency(), entry.getCreatedAt());
    }
}
