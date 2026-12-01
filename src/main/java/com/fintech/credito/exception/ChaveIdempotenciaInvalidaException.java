package com.fintech.credito.exception;

public class ChaveIdempotenciaInvalidaException extends RuntimeException {
    public ChaveIdempotenciaInvalidaException() {
        super("Use Idempotency-Key com 1 a 128 caracteres alfanuméricos, hífen, ponto, dois-pontos ou sublinhado.");
    }
}
