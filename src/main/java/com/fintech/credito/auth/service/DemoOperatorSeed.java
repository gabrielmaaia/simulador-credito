package com.fintech.credito.auth.service;

import com.fintech.credito.auth.model.Papel;
import com.fintech.credito.auth.model.Usuario;
import com.fintech.credito.auth.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class DemoOperatorSeed implements ApplicationRunner {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final boolean enabled;
    private final String email;
    private final String password;

    public DemoOperatorSeed(UsuarioRepository usuarios, PasswordEncoder encoder,
            @Value("${app.security.demo-operator.enabled:false}") boolean enabled,
            @Value("${app.security.demo-operator.email:analista@motor.local}") String email,
            @Value("${app.security.demo-operator.password:Analista123!}") String password) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.enabled = enabled;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        String normalized = Usuario.normalizarEmail(email);
        if (enabled && usuarios.findByEmail(normalized).isEmpty()) {
            usuarios.save(new Usuario("Analista de Demonstração", normalized,
                    encoder.encode(password), Papel.ANALISTA));
        }
    }
}
