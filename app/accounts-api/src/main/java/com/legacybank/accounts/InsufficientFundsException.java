package com.legacybank.accounts;

public class InsufficientFundsException extends BankException {

    public InsufficientFundsException(long id) {
        super("insufficient funds on account " + id);
    }
}
