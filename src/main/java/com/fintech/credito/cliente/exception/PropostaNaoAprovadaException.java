package com.fintech.credito.cliente.exception;
public class PropostaNaoAprovadaException extends RuntimeException {
    public PropostaNaoAprovadaException() { super("A proposta ainda não está aprovada para aceite."); }
}
