package com.fintech.credito.fontes;

import com.fintech.credito.model.Proposta;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class OrquestradorFontes {
    private final FonteRenda fonteRenda;
    private final FonteHistorico fonteHistorico;
    private final ExecutorResilienteFonte executorResiliente;
    private final CircuitBreakerFonte circuitoRenda;
    private final CircuitBreakerFonte circuitoHistorico;
    private final ExecutorService coordenador;
    private final long margemTimeoutMs;

    public OrquestradorFontes(
            FonteRenda fonteRenda,
            FonteHistorico fonteHistorico,
            ExecutorResilienteFonte executorResiliente,
            @Qualifier("circuitoRenda") CircuitBreakerFonte circuitoRenda,
            @Qualifier("circuitoHistorico") CircuitBreakerFonte circuitoHistorico,
            @Qualifier("fontesCoordenador") ExecutorService coordenador,
            @Value("${app.resiliencia.margem-timeout-ms:250}") long margemTimeoutMs) {
        this.fonteRenda = fonteRenda;
        this.fonteHistorico = fonteHistorico;
        this.executorResiliente = executorResiliente;
        this.circuitoRenda = circuitoRenda;
        this.circuitoHistorico = circuitoHistorico;
        this.coordenador = coordenador;
        if (margemTimeoutMs < 0 || margemTimeoutMs > 10_000) {
            throw new IllegalArgumentException("margem-timeout-ms deve ficar entre 0 e 10000");
        }
        this.margemTimeoutMs = margemTimeoutMs;
    }

    public DadosFontesAvaliacao consultarEmParalelo(Proposta proposta) {
        long inicio = System.nanoTime();
        Future<ConsultaFonte<DadosRenda>> renda = coordenador.submit(() -> executorResiliente.executar(
                FonteRendaSimulada.NOME, () -> fonteRenda.consultar(proposta), circuitoRenda));
        Future<ConsultaFonte<DadosHistorico>> historico = coordenador.submit(() -> executorResiliente.executar(
                FonteHistoricoSimulada.NOME, () -> fonteHistorico.consultar(proposta), circuitoHistorico));

        long limiteNanos = TimeUnit.MILLISECONDS.toNanos(
                executorResiliente.duracaoMaximaMs() + margemTimeoutMs);
        long deadline = inicio + limiteNanos;
        ConsultaFonte<DadosRenda> resultadoRenda = null;
        ConsultaFonte<DadosHistorico> resultadoHistorico = null;
        Throwable falha = null;

        try {
            resultadoRenda = renda.get(tempoRestante(deadline), TimeUnit.NANOSECONDS);
        } catch (ExecutionException ex) {
            falha = causa(ex);
        } catch (TimeoutException ex) {
            falha = new FonteIndisponivelException(
                    FonteRendaSimulada.NOME, 0, circuitoRenda.estado().name(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            falha = ex;
        }

        try {
            resultadoHistorico = historico.get(tempoRestante(deadline), TimeUnit.NANOSECONDS);
        } catch (ExecutionException ex) {
            if (falha == null) {
                falha = causa(ex);
            }
        } catch (TimeoutException ex) {
            if (falha == null) {
                falha = new FonteIndisponivelException(
                        FonteHistoricoSimulada.NOME, 0, circuitoHistorico.estado().name(), ex);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (falha == null) {
                falha = ex;
            }
        }

        if (falha != null) {
            renda.cancel(true);
            historico.cancel(true);
            if (falha instanceof FonteIndisponivelException indisponivel) {
                throw indisponivel;
            }
            throw new FonteIndisponivelException("FONTES_SIMULADAS", 0, "INDEFINIDO", falha);
        }

        long tempoParaleloMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
        return new DadosFontesAvaliacao(resultadoRenda, resultadoHistorico, Math.max(0, tempoParaleloMs));
    }

    private static long tempoRestante(long deadline) throws TimeoutException {
        long restante = deadline - System.nanoTime();
        if (restante <= 0) {
            throw new TimeoutException("Tempo total da consulta às fontes excedido.");
        }
        return restante;
    }

    private static Throwable causa(ExecutionException ex) {
        return ex.getCause() == null ? ex : ex.getCause();
    }
}
