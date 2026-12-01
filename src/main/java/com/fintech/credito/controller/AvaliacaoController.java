package com.fintech.credito.controller;

import com.fintech.credito.dto.AvaliacaoResponse;
import com.fintech.credito.exception.ApiError;
import com.fintech.credito.service.AvaliacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "2. Avaliações", description = "Avaliações de crédito com fontes simuladas e proteção contra repetição")
@SecurityRequirement(name = "bearerAuth")
public class AvaliacaoController {
    private final AvaliacaoService service;

    public AvaliacaoController(AvaliacaoService service) {
        this.service = service;
    }

    @PostMapping("/propostas/{id}/avaliacoes")
    @Operation(summary = "Avaliar proposta; repetir Idempotency-Key devolve o mesmo snapshot")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Avaliação criada ou replay idempotente",
                    content = @Content(schema = @Schema(implementation = AvaliacaoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Identificador ou chave inválida",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Proposta inexistente",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Proposta aceita ou chave usada em outra proposta",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Fonte simulada indisponível após timeout/retry",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<AvaliacaoResponse> avaliar(
            @PathVariable("id") UUID propostaId,
            @Parameter(description = "Chave única por tentativa lógica; reutilize-a ao repetir a requisição", required = true)
            @RequestHeader("Idempotency-Key") String chaveIdempotencia) {
        AvaliacaoResponse avaliacao = service.avaliar(propostaId, chaveIdempotencia);
        return ResponseEntity.created(URI.create("/avaliacoes/" + avaliacao.id())).body(avaliacao);
    }

    @GetMapping("/avaliacoes/{id}")
    @Operation(summary = "Consultar avaliação salva")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Avaliação encontrada",
                    content = @Content(schema = @Schema(implementation = AvaliacaoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Avaliação inexistente",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public AvaliacaoResponse consultar(@PathVariable UUID id) {
        return service.consultar(id);
    }
}
