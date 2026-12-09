package com.payment.ledger_api.api;

import java.math.BigDecimal;

public record BalanceResponse(String accountReference, String currency, BigDecimal balance) {
}
