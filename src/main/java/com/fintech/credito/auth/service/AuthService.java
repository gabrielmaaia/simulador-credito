package com.fintech.credito.auth.service;

import com.fintech.credito.auth.DuplicateEmailException;
import com.fintech.credito.auth.InvalidCredentialsException;
import com.fintech.credito.auth.dto.AuthDtos.LoginRequest;
import com.fintech.credito.auth.dto.AuthDtos.LoginResponse;
import com.fintech.credito.auth.dto.AuthDtos.RegistrarRequest;
import com.fintech.credito.auth.dto.AuthDtos.UsuarioResponse;
import com.fintech.credito.auth.model.Papel;
import com.fintech.credito.auth.model.Usuario;
import com.fintech.credito.auth.repository.UsuarioRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration jwtTtl;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.jwtTtl = Duration.ofHours(2);
    }

    @Transactional
    public UsuarioResponse registrar(RegistrarRequest request) {
        String email = Usuario.normalizarEmail(request.email());
        if (usuarios.existsByEmail(email)) throw new DuplicateEmailException();
        Usuario usuario = new Usuario(request.nome(), email,
                passwordEncoder.encode(request.senha()), Papel.CLIENTE);
        try {
            Usuario salvo = usuarios.saveAndFlush(usuario);
            return response(salvo);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException();
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        return usuarios.findByEmail(Usuario.normalizarEmail(request.email()))
                .filter(usuario -> passwordEncoder.matches(request.senha(), usuario.getSenhaHash()))
                .map(this::tokenResponse)
                .orElseThrow(InvalidCredentialsException::new);
    }

    private LoginResponse tokenResponse(Usuario usuario) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(jwtTtl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(Objects.requireNonNull(usuario.getId()).toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("role", usuario.getPapel().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", jwtTtl.toSeconds(), usuario.getPapel(), usuario.getNome());
    }

    private static UsuarioResponse response(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel());
    }
}
