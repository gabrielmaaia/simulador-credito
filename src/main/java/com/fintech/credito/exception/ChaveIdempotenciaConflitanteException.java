package com.fintech.credito.exception;

public class ChaveIdempotenciaConflitanteException extends RuntimeException {
    public ChaveIdempotenciaConflitanteException(String chave) {
        super("A chave Idempotency-Key já foi usada em outra proposta: " + chave);
    }
}
