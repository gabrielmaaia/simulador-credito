package com.fintech.credito.auth;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("E-mail já cadastrado.");
    }
}
