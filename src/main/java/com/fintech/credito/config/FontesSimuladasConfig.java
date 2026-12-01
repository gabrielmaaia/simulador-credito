package com.fintech.credito.config;

import com.fintech.credito.fontes.CircuitBreakerFonte;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FontesSimuladasConfig {
    @Bean(name = "fontesCoordenador", destroyMethod = "shutdown")
    ExecutorService fontesCoordenador() {
        return Executors.newFixedThreadPool(4, Thread.ofPlatform().name("fontes-coordenador-", 0).factory());
    }

    @Bean(name = "fontesChamadas", destroyMethod = "shutdown")
    ExecutorService fontesChamadas() {
        return Executors.newFixedThreadPool(8, Thread.ofPlatform().name("fontes-chamada-", 0).factory());
    }

    @Bean(name = "circuitoRenda")
    CircuitBreakerFonte circuitoRenda(
            @Value("${app.resiliencia.limite-falhas:2}") int limiteFalhas,
            @Value("${app.resiliencia.circuito-aberto-ms:10000}") long abertoMs) {
        return new CircuitBreakerFonte(limiteFalhas, abertoMs);
    }

    @Bean(name = "circuitoHistorico")
    CircuitBreakerFonte circuitoHistorico(
            @Value("${app.resiliencia.limite-falhas:2}") int limiteFalhas,
            @Value("${app.resiliencia.circuito-aberto-ms:10000}") long abertoMs) {
        return new CircuitBreakerFonte(limiteFalhas, abertoMs);
    }
}
