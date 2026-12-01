package com.fintech.credito.cliente.controller;

import com.fintech.credito.cliente.dto.ClientePropostaRequest;
import com.fintech.credito.cliente.dto.ClientePropostaResponse;
import com.fintech.credito.cliente.service.ClientePropostaService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cliente/propostas")
@SecurityRequirement(name = "bearerAuth")
public class ClientePropostaController {
    private final ClientePropostaService service;
    public ClientePropostaController(ClientePropostaService service) { this.service = service; }
    @PostMapping
    public ResponseEntity<ClientePropostaResponse> cadastrar(@Valid @RequestBody ClientePropostaRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        ClientePropostaResponse response = service.cadastrar(request, titular(jwt));
        return ResponseEntity.created(URI.create("/cliente/propostas/" + response.id())).body(response);
    }
    @GetMapping
    public List<ClientePropostaResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return service.listar(titular(jwt));
    }
    @GetMapping("/{id}")
    public ClientePropostaResponse consultar(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.consultar(id, titular(jwt));
    }
    @PostMapping("/{id}/aceite")
    public ClientePropostaResponse aceitar(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.aceitar(id, titular(jwt));
    }
    private UUID titular(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
}
