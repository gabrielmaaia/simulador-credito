package com.fintech.credito.auth;

import com.fintech.credito.auth.dto.AuthDtos.LoginRequest;
import com.fintech.credito.auth.dto.AuthDtos.LoginResponse;
import com.fintech.credito.auth.dto.AuthDtos.RegistrarRequest;
import com.fintech.credito.auth.dto.AuthDtos.UsuarioResponse;
import com.fintech.credito.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) { this.service = service; }

    @PostMapping("/registrar")
    @Operation(summary = "Registrar conta de cliente")
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegistrarRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Obter JWT para usuário")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }
}
