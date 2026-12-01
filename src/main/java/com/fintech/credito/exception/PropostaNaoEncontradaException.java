package com.fintech.credito.exception;
import java.util.UUID;
public class PropostaNaoEncontradaException extends RuntimeException {
    public PropostaNaoEncontradaException(UUID id){super("Proposta nao encontrada: "+id);}
}
