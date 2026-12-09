package com.payment.ledger_api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "ledger_transactions")
public class LedgerTransaction {

    @Id
    private UUID id;

    @Column(name = "idempotency_key", nullable = false, unique = true, updatable = false)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, updatable = false)
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    @Column
    private String reference;

    @ManyToOne
    @JoinColumn(name = "reversal_of_transaction_id")
    private LedgerTransaction reversalOf;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    protected LedgerTransaction() {
    }

    public LedgerTransaction(UUID id, String idempotencyKey, String reference, OffsetDateTime now) {
        this.id = id;
        this.idempotencyKey = idempotencyKey;
        this.transactionType = TransactionType.TRANSFER;
        this.status = TransactionStatus.COMPLETED;
        this.reference = reference;
        this.createdAt = now;
        this.completedAt = now;
    }

    public static LedgerTransaction reversal(UUID id, String idempotencyKey, LedgerTransaction original,
                                             String reference, OffsetDateTime now) {
        LedgerTransaction transaction = new LedgerTransaction();
        transaction.id = id;
        transaction.idempotencyKey = idempotencyKey;
        transaction.transactionType = TransactionType.REVERSAL;
        transaction.status = TransactionStatus.COMPLETED;
        transaction.reference = reference;
        transaction.reversalOf = original;
        transaction.createdAt = now;
        transaction.completedAt = now;
        return transaction;
    }

    public void markReversed() {
        this.status = TransactionStatus.REVERSED;
    }

    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public TransactionType getTransactionType() { return transactionType; }
    public TransactionStatus getStatus() { return status; }
    public String getReference() { return reference; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
}
