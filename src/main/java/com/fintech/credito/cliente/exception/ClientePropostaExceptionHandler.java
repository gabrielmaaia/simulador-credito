package com.fintech.credito.cliente.exception;

import com.fintech.credito.exception.ApiError;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice(basePackages = "com.fintech.credito.cliente")
public class ClientePropostaExceptionHandler {
    @ExceptionHandler(ClientePropostaNaoEncontradaException.class)
    public ResponseEntity<ApiError> naoEncontrada(ClientePropostaNaoEncontradaException ex, WebRequest request) {
        return erro(HttpStatus.NOT_FOUND, "PROPOSTA_NAO_ENCONTRADA", ex, request);
    }
    @ExceptionHandler(PropostaNaoAprovadaException.class)
    public ResponseEntity<ApiError> naoAprovada(PropostaNaoAprovadaException ex, WebRequest request) {
        return erro(HttpStatus.CONFLICT, "PROPOSTA_NAO_APROVADA", ex, request);
    }
    private ResponseEntity<ApiError> erro(HttpStatus status, String codigo, Exception ex, WebRequest request) {
        String caminho = request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : "";
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), codigo,
                ex.getMessage(), caminho, List.of(ex.getMessage())));
    }
}
