package com.fintech.credito.auth.dto;

import com.fintech.credito.auth.model.Papel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegistrarRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 72) String senha) {
        public RegistrarRequest {
            if (nome != null) nome = nome.trim();
            if (email != null) email = email.trim();
        }
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 72) String senha) {
        public LoginRequest {
            if (email != null) email = email.trim();
        }
    }

    public record UsuarioResponse(UUID id, String nome, String email, Papel papel) {}

    public record LoginResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            Papel papel,
            String nome) {}

    public record AuthError(String mensagem) {}
}
