package com.fintech.credito.cliente.exception;
import java.util.UUID;
public class ClientePropostaNaoEncontradaException extends RuntimeException {
    public ClientePropostaNaoEncontradaException(UUID id) { super("Proposta não encontrada: " + id); }
}
