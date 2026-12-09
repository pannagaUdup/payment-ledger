package com.payment.ledger_api.api;

import com.payment.ledger_api.domain.Account;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AccountResponse(UUID id, String accountReference, String currency, String status,
                              OffsetDateTime createdAt) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getAccountReference(), account.getCurrency(),
                account.getStatus().name(), account.getCreatedAt());
    }
}
