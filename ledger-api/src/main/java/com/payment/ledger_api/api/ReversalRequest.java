package com.payment.ledger_api.api;

import jakarta.validation.constraints.Size;

public record ReversalRequest(@Size(max = 255) String reference) {
}
