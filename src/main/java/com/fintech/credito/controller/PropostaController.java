package com.fintech.credito.controller;

import com.fintech.credito.dto.PropostaRequest;
import com.fintech.credito.dto.PropostaResponse;
import com.fintech.credito.exception.ApiError;
import com.fintech.credito.service.PropostaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/propostas")
@Tag(name = "1. Propostas", description = "Cadastro, consulta e avaliação")
@SecurityRequirement(name = "bearerAuth")
public class PropostaController {

    private final PropostaService service;

    public PropostaController(PropostaService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Cadastrar proposta fictícia")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Proposta cadastrada",
                    content = @Content(schema = @Schema(implementation = PropostaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Entrada inválida",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<PropostaResponse> cadastrar(@Valid @RequestBody PropostaRequest entrada) {
        PropostaResponse proposta = service.cadastrar(entrada);
        return ResponseEntity.created(URI.create("/propostas/" + proposta.id())).body(proposta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar proposta e última avaliação")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Proposta encontrada",
                    content = @Content(schema = @Schema(implementation = PropostaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Proposta inexistente",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public PropostaResponse consultar(@PathVariable UUID id) {
        return service.consultar(id);
    }
}
