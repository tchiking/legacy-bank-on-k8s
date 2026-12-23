package com.legacybank.accounts;

public class InvalidTransferException extends BankException {

    public InvalidTransferException(String message) {
        super(message);
    }
}
