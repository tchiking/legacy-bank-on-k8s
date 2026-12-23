package com.legacybank.accounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AccountTest {

    @Test
    void debitAndCredit() {
        Account account = new Account(1L, "alice", new BigDecimal("10.00"));

        account.debit(new BigDecimal("4.00"));
        account.credit(new BigDecimal("1.50"));

        assertEquals(new BigDecimal("7.50"), account.getBalance());
    }

    @Test
    void debitBelowZeroIsRefusedAndLeavesBalanceAlone() {
        Account account = new Account(1L, "alice", new BigDecimal("10.00"));

        assertThrows(InsufficientFundsException.class, () -> account.debit(new BigDecimal("10.01")));
        assertEquals(new BigDecimal("10.00"), account.getBalance());
    }
}
