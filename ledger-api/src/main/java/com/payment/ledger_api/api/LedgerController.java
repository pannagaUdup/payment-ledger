package com.payment.ledger_api.api;

import com.payment.ledger_api.service.LedgerService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @PostMapping("/accounts")
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ledgerService.createAccount(request));
    }

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ledgerService.transfer(idempotencyKey, request));
    }

    @PostMapping("/transactions/{transactionId}/reversals")
    public ResponseEntity<TransferResponse> reverse(@PathVariable UUID transactionId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ReversalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ledgerService.reverse(idempotencyKey, transactionId, request));
    }

    @GetMapping("/transactions/{transactionId}")
    public TransferResponse transaction(@PathVariable UUID transactionId) {
        return ledgerService.findTransaction(transactionId);
    }

    @GetMapping("/accounts/{accountReference}/balance")
    public BalanceResponse balance(@PathVariable String accountReference) {
        return ledgerService.balance(accountReference);
    }

    @GetMapping("/accounts/{accountReference}/entries")
    public List<LedgerEntryResponse> entries(@PathVariable String accountReference) {
        return ledgerService.entries(accountReference);
    }
}
