package com.fintech.credito.exception;

import com.fintech.credito.fontes.FonteIndisponivelException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private ResponseEntity<ApiError> erro(
            int status, String codigo, String mensagem, List<String> detalhes, HttpServletRequest req) {
        return ResponseEntity.status(status).body(
                new ApiError(Instant.now(), status, codigo, mensagem, req.getRequestURI(), detalhes));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validacao(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<String> detalhes = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage()).sorted().toList();
        return erro(400, "VALIDACAO", "Os dados da proposta sao invalidos", detalhes, req);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> requisicao(Exception ex, HttpServletRequest req) {
        return erro(400, "REQUISICAO_INVALIDA", "JSON, enum ou identificador invalido", List.of(), req);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> cabecalhoAusente(MissingRequestHeaderException ex, HttpServletRequest req) {
        return erro(400, "CHAVE_IDEMPOTENCIA_OBRIGATORIA",
                "O cabeçalho Idempotency-Key é obrigatório para avaliar.", List.of(), req);
    }

    @ExceptionHandler(ChaveIdempotenciaInvalidaException.class)
    public ResponseEntity<ApiError> chaveInvalida(ChaveIdempotenciaInvalidaException ex, HttpServletRequest req) {
        return erro(400, "CHAVE_IDEMPOTENCIA_INVALIDA", ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(ChaveIdempotenciaConflitanteException.class)
    public ResponseEntity<ApiError> chaveConflitante(
            ChaveIdempotenciaConflitanteException ex, HttpServletRequest req) {
        return erro(409, "CHAVE_IDEMPOTENCIA_CONFLITANTE", ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(FonteIndisponivelException.class)
    public ResponseEntity<ApiError> fonteIndisponivel(FonteIndisponivelException ex, HttpServletRequest req) {
        String detalhe = "fonte=" + ex.getFonte() + "; tentativas=" + ex.getTentativas()
                + "; circuito=" + ex.getCircuito();
        return erro(503, "FONTE_INDISPONIVEL", ex.getMessage(), List.of(detalhe), req);
    }

    @ExceptionHandler(PropostaNaoEncontradaException.class)
    public ResponseEntity<ApiError> inexistente(PropostaNaoEncontradaException ex, HttpServletRequest req) {
        return erro(404, "NAO_ENCONTRADO", ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(AvaliacaoNaoEncontradaException.class)
    public ResponseEntity<ApiError> avaliacaoInexistente(
            AvaliacaoNaoEncontradaException ex, HttpServletRequest req) {
        return erro(404, "AVALIACAO_NAO_ENCONTRADA", ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(PropostaJaAceitaException.class)
    public ResponseEntity<ApiError> propostaJaAceita(PropostaJaAceitaException ex, HttpServletRequest req) {
        return erro(409, "PROPOSTA_JA_ACEITA", ex.getMessage(), List.of(), req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> rota(NoResourceFoundException ex, HttpServletRequest req) {
        return erro(404, "ROTA_INEXISTENTE", "Endpoint nao disponivel nesta etapa", List.of(), req);
    }
}
