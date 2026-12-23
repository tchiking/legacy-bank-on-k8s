package com.legacybank.accounts;

import java.math.BigDecimal;
import java.time.Instant;

/** CDI event fired inside the transfer transaction; observed after commit. */
public record TransferCompleted(long transferId, long from, long to, BigDecimal amount, Instant createdAt) {

    static TransferCompleted of(Transfer t) {
        return new TransferCompleted(t.getId(), t.getFromAccount(), t.getToAccount(), t.getAmount(), t.getCreatedAt());
    }
}
