package com.legacybank.accounts;

/** Base of the business errors the REST layer turns into 4xx responses. */
public abstract class BankException extends RuntimeException {

    protected BankException(String message) {
        super(message);
    }
}
