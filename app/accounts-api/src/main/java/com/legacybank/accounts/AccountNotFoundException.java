package com.legacybank.accounts;

public class AccountNotFoundException extends BankException {

    public AccountNotFoundException(long id) {
        super("account " + id + " not found");
    }
}
