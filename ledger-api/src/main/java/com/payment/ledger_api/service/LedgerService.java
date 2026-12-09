package com.payment.ledger_api.service;

import com.payment.ledger_api.api.AccountResponse;
import com.payment.ledger_api.api.BalanceResponse;
import com.payment.ledger_api.api.CreateAccountRequest;
import com.payment.ledger_api.api.LedgerEntryResponse;
import com.payment.ledger_api.api.ReversalRequest;
import com.payment.ledger_api.api.TransferRequest;
import com.payment.ledger_api.api.TransferResponse;
import com.payment.ledger_api.domain.Account;
import com.payment.ledger_api.domain.AccountStatus;
import com.payment.ledger_api.domain.EntryType;
import com.payment.ledger_api.domain.LedgerEntry;
import com.payment.ledger_api.domain.LedgerTransaction;
import com.payment.ledger_api.domain.OutboxEvent;
import com.payment.ledger_api.repository.AccountRepository;
import com.payment.ledger_api.repository.LedgerEntryRepository;
import com.payment.ledger_api.repository.LedgerTransactionRepository;
import com.payment.ledger_api.repository.OutboxEventRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

    private final AccountRepository accountRepository;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;
    private final OutboxEventRepository outboxEventRepository;

    public LedgerService(AccountRepository accountRepository, LedgerTransactionRepository transactionRepository,
                         LedgerEntryRepository entryRepository, OutboxEventRepository outboxEventRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        String reference = request.accountReference().trim();
        if (accountRepository.findByAccountReference(reference).isPresent()) {
            throw new ConflictException("Account reference already exists: " + reference);
        }
        Account account = new Account(UUID.randomUUID(), reference, request.currency(), now());
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public TransferResponse transfer(String idempotencyKey, TransferRequest request) {
        String key = requireIdempotencyKey(idempotencyKey);
        var existing = transactionRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return TransferResponse.from(existing.get());
        }
        if (request.sourceAccountReference().equals(request.destinationAccountReference())) {
            throw new ConflictException("Source and destination accounts must differ");
        }

        Account[] lockedAccounts = lockAccountsInStableOrder(request.sourceAccountReference(),
                request.destinationAccountReference());
        Account source = lockedAccounts[0];
        Account destination = lockedAccounts[1];
        validateTransfer(source, destination, request);

        OffsetDateTime timestamp = now();
        LedgerTransaction transaction = transactionRepository.save(
                new LedgerTransaction(UUID.randomUUID(), key, request.reference(), timestamp));
        BigDecimal amount = request.amount().setScale(4);
        entryRepository.saveAll(List.of(
                new LedgerEntry(UUID.randomUUID(), transaction, source, EntryType.DEBIT, amount,
                        request.currency(), timestamp),
                new LedgerEntry(UUID.randomUUID(), transaction, destination, EntryType.CREDIT, amount,
                        request.currency(), timestamp)));
        outboxEventRepository.save(new OutboxEvent(UUID.randomUUID(), transaction.getId(), "ledger.transfer.completed.v1",
                transactionCompletedPayload(transaction, source, destination, amount), timestamp));

        return TransferResponse.from(transaction);
    }

    @Transactional(readOnly = true)
    public TransferResponse findTransaction(UUID transactionId) {
        return transactionRepository.findById(transactionId)
                .map(TransferResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));
    }

    @Transactional
    public TransferResponse reverse(String idempotencyKey, UUID originalTransactionId, ReversalRequest request) {
        String key = requireIdempotencyKey(idempotencyKey);
        var existing = transactionRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return TransferResponse.from(existing.get());
        }

        LedgerTransaction original = transactionRepository.findById(originalTransactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + originalTransactionId));
        if (original.getTransactionType() != com.payment.ledger_api.domain.TransactionType.TRANSFER
                || original.getStatus() != com.payment.ledger_api.domain.TransactionStatus.COMPLETED) {
            throw new ConflictException("Only completed transfers can be reversed");
        }
        if (transactionRepository.existsByReversalOf_Id(originalTransactionId)) {
            throw new ConflictException("Transaction has already been reversed: " + originalTransactionId);
        }

        List<LedgerEntry> originalEntries = entryRepository.findByTransactionIdOrderByCreatedAtAsc(originalTransactionId);
        if (originalEntries.size() != 2) {
            throw new IllegalStateException("Transfer does not contain exactly two ledger entries");
        }
        LedgerEntry debit = originalEntries.stream().filter(entry -> entry.getEntryType() == EntryType.DEBIT)
                .findFirst().orElseThrow(() -> new IllegalStateException("Transfer is missing its debit entry"));
        LedgerEntry credit = originalEntries.stream().filter(entry -> entry.getEntryType() == EntryType.CREDIT)
                .findFirst().orElseThrow(() -> new IllegalStateException("Transfer is missing its credit entry"));
        Account[] lockedAccounts = lockAccountsInStableOrder(debit.getAccountReference(), credit.getAccountReference());
        Account originalDebitAccount = debit.getAccountReference().equals(lockedAccounts[0].getAccountReference())
                ? lockedAccounts[0] : lockedAccounts[1];
        Account originalCreditAccount = credit.getAccountReference().equals(lockedAccounts[0].getAccountReference())
                ? lockedAccounts[0] : lockedAccounts[1];

        OffsetDateTime timestamp = now();
        LedgerTransaction reversal = transactionRepository.save(LedgerTransaction.reversal(UUID.randomUUID(), key,
                original, request.reference(), timestamp));
        entryRepository.saveAll(List.of(
                new LedgerEntry(UUID.randomUUID(), reversal, originalDebitAccount, EntryType.CREDIT, debit.getAmount(),
                        debit.getCurrency(), timestamp),
                new LedgerEntry(UUID.randomUUID(), reversal, originalCreditAccount, EntryType.DEBIT, credit.getAmount(),
                        credit.getCurrency(), timestamp)));
        original.markReversed();
        outboxEventRepository.save(new OutboxEvent(UUID.randomUUID(), reversal.getId(), "ledger.transfer.reversed.v1",
                transactionCompletedPayload(reversal, originalDebitAccount, originalCreditAccount, debit.getAmount()), timestamp));
        return TransferResponse.from(reversal);
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(String accountReference) {
        Account account = findAccount(accountReference);
        BigDecimal balance = entryRepository.balanceForAccount(account.getId());
        return new BalanceResponse(account.getAccountReference(), account.getCurrency(), balance);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> entries(String accountReference) {
        Account account = findAccount(accountReference);
        return entryRepository.findByAccountIdOrderByCreatedAtDesc(account.getId()).stream()
                .map(LedgerEntryResponse::from)
                .toList();
    }

    private Account[] lockAccountsInStableOrder(String sourceReference, String destinationReference) {
        String firstReference = sourceReference.compareTo(destinationReference) < 0 ? sourceReference : destinationReference;
        String secondReference = sourceReference.compareTo(destinationReference) < 0 ? destinationReference : sourceReference;
        Account first = accountRepository.findByReferenceForUpdate(firstReference)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + firstReference));
        Account second = accountRepository.findByReferenceForUpdate(secondReference)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + secondReference));
        return sourceReference.equals(firstReference) ? new Account[]{first, second} : new Account[]{second, first};
    }

    private void validateTransfer(Account source, Account destination, TransferRequest request) {
        if (source.getStatus() != AccountStatus.ACTIVE || destination.getStatus() != AccountStatus.ACTIVE) {
            throw new ConflictException("Transfers require active accounts");
        }
        if (!source.getCurrency().equals(request.currency()) || !destination.getCurrency().equals(request.currency())) {
            throw new ConflictException("Transfer currency must match both account currencies");
        }
    }

    private Account findAccount(String reference) {
        return accountRepository.findByAccountReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + reference));
    }

    private String requireIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            throw new ConflictException("Idempotency-Key header is required");
        }
        return key.trim();
    }

    private String transactionCompletedPayload(LedgerTransaction transaction, Account source, Account destination,
                                            BigDecimal amount) {
        return "{\"eventId\":\"%s\",\"transactionId\":\"%s\",\"sourceAccountReference\":\"%s\","
                + "\"destinationAccountReference\":\"%s\",\"amount\":%s,\"currency\":\"%s\",\"occurredAt\":\"%s\"}"
                .formatted(UUID.randomUUID(), transaction.getId(), source.getAccountReference(),
                destination.getAccountReference(), amount, source.getCurrency(), transaction.getCompletedAt());
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }
}
