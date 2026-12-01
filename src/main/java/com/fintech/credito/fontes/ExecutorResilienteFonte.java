package com.fintech.credito.fontes;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ExecutorResilienteFonte {
    private final ExecutorService chamadas;
    private final int maxTentativas;
    private final long timeoutMs;
    private final long esperaRetryMs;

    public ExecutorResilienteFonte(
            @Qualifier("fontesChamadas") ExecutorService chamadas,
            @Value("${app.resiliencia.max-tentativas:2}") int maxTentativas,
            @Value("${app.resiliencia.timeout-ms:700}") long timeoutMs,
            @Value("${app.resiliencia.espera-retry-ms:40}") long esperaRetryMs) {
        if (maxTentativas < 1 || maxTentativas > 5) {
            throw new IllegalArgumentException("max-tentativas deve ficar entre 1 e 5");
        }
        if (timeoutMs < 1 || timeoutMs > 60_000) {
            throw new IllegalArgumentException("timeout-ms deve ficar entre 1 e 60000");
        }
        if (esperaRetryMs < 0 || esperaRetryMs > 10_000) {
            throw new IllegalArgumentException("espera-retry-ms deve ficar entre 0 e 10000");
        }
        this.chamadas = chamadas;
        this.maxTentativas = maxTentativas;
        this.timeoutMs = timeoutMs;
        this.esperaRetryMs = esperaRetryMs;
    }

    public <T> ConsultaFonte<T> executar(String nome, Callable<T> chamada, CircuitBreakerFonte circuito) {
        long inicio = System.nanoTime();
        int tentativas = 0;
        Throwable ultimaFalha = null;

        for (int tentativa = 1; tentativa <= maxTentativas; tentativa++) {
            if (!circuito.permitirChamada()) {
                throw new FonteIndisponivelException(
                        nome, tentativas, circuito.estado().name(), ultimaFalha);
            }
            tentativas++;
            Future<T> futuro = chamadas.submit(chamada);
            try {
                T dados = futuro.get(timeoutMs, TimeUnit.MILLISECONDS);
                circuito.registrarSucesso();
                long duracaoMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
                return new ConsultaFonte<>(dados, tentativas, Math.max(0, duracaoMs));
            } catch (TimeoutException ex) {
                futuro.cancel(true);
                ultimaFalha = ex;
                circuito.registrarFalha();
            } catch (ExecutionException ex) {
                ultimaFalha = ex.getCause() == null ? ex : ex.getCause();
                circuito.registrarFalha();
            } catch (InterruptedException ex) {
                futuro.cancel(true);
                Thread.currentThread().interrupt();
                ultimaFalha = ex;
                circuito.registrarFalha();
                throw new FonteIndisponivelException(nome, tentativas, circuito.estado().name(), ex);
            } catch (RuntimeException ex) {
                ultimaFalha = ex;
                circuito.registrarFalha();
            }

            if (tentativa < maxTentativas && esperaRetryMs > 0) {
                try {
                    Thread.sleep(esperaRetryMs);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new FonteIndisponivelException(nome, tentativas, circuito.estado().name(), ex);
                }
            }
        }
        throw new FonteIndisponivelException(nome, tentativas, circuito.estado().name(), ultimaFalha);
    }

    public long duracaoMaximaMs() {
        return maxTentativas * timeoutMs + Math.max(0, maxTentativas - 1) * esperaRetryMs;
    }
}
