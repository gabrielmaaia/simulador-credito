package com.fintech.credito.auth;

import com.fintech.credito.auth.dto.AuthDtos.AuthError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackageClasses = AuthController.class)
public class AuthRestControllerAdvice {
    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<AuthError> duplicado(DuplicateEmailException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new AuthError(ex.getMessage()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<AuthError> credenciais(InvalidCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new AuthError("E-mail ou senha inválidos."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AuthError> integridade(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new AuthError("E-mail já cadastrado."));
    }
}
