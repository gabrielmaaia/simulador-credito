package com.fintech.credito.fontes;

import com.fintech.credito.model.Proposta;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FonteRendaSimulada implements FonteRenda {
    public static final String NOME = "RENDA_SIMULADA";

    private final long atrasoMs;
    private final AtomicInteger falhasRestantes;

    public FonteRendaSimulada(
            @Value("${app.fontes.simuladas.renda.atraso-ms:25}") long atrasoMs,
            @Value("${app.fontes.simuladas.renda.falhas-iniciais:0}") int falhasIniciais) {
        if (atrasoMs < 0 || atrasoMs > 60_000) {
            throw new IllegalArgumentException("atraso-ms da fonte de renda deve ficar entre 0 e 60000");
        }
        if (falhasIniciais < 0 || falhasIniciais > 100) {
            throw new IllegalArgumentException("falhas-iniciais da fonte de renda deve ficar entre 0 e 100");
        }
        this.atrasoMs = atrasoMs;
        this.falhasRestantes = new AtomicInteger(falhasIniciais);
    }

    @Override
    public DadosRenda consultar(Proposta proposta) {
        aguardar(atrasoMs);
        if (consumirFalhaConfigurada()) {
            throw new IllegalStateException("Falha transitória configurada na fonte simulada de renda.");
        }
        return new DadosRenda(
                proposta.getRendaMensal(),
                NOME,
                "valor declarado no cadastro, repetido por uma fonte local simulada; nenhuma consulta externa");
    }

    private boolean consumirFalhaConfigurada() {
        return falhasRestantes.getAndUpdate(valor -> valor > 0 ? valor - 1 : 0) > 0;
    }

    private static void aguardar(long atrasoMs) {
        if (atrasoMs == 0) {
            return;
        }
        try {
            Thread.sleep(atrasoMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Consulta simulada de renda interrompida pelo timeout.", ex);
        }
    }
}
