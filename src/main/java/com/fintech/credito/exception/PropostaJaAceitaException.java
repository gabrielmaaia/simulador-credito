package com.fintech.credito.exception;

import java.util.UUID;

public class PropostaJaAceitaException extends RuntimeException {
    public PropostaJaAceitaException(UUID id) {
        super("A proposta " + id + " já foi aceita e não pode ser reavaliada.");
    }
}
