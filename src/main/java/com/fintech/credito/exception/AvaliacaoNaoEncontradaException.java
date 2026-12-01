package com.fintech.credito.exception;

import java.util.UUID;

public class AvaliacaoNaoEncontradaException extends RuntimeException {
    public AvaliacaoNaoEncontradaException(UUID id) {
        super("Avaliacao nao encontrada: " + id);
    }
}
