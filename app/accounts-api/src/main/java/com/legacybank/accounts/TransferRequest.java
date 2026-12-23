package com.legacybank.accounts;

import java.math.BigDecimal;

/** Body of POST /transfers: {"from": 1, "to": 2, "amount": 25.00} */
public record TransferRequest(Long from, Long to, BigDecimal amount) {
}
