package com.payment.ledger_api.api;

import com.payment.ledger_api.domain.LedgerTransaction;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TransferResponse(UUID transactionId, String status, String type, String reference,
                               OffsetDateTime createdAt, OffsetDateTime completedAt) {
    public static TransferResponse from(LedgerTransaction transaction) {
        return new TransferResponse(transaction.getId(), transaction.getStatus().name(),
                transaction.getTransactionType().name(), transaction.getReference(), transaction.getCreatedAt(),
                transaction.getCompletedAt());
    }
}
