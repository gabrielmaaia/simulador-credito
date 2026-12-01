package com.fintech.credito.fontes;

import com.fintech.credito.model.Proposta;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FonteHistoricoSimulada implements FonteHistorico {
    public static final String NOME = "HISTORICO_SIMULADO";

    private final long atrasoMs;
    private final int ocorrenciasNegativas;
    private final AtomicInteger falhasRestantes;

    public FonteHistoricoSimulada(
            @Value("${app.fontes.simuladas.historico.atraso-ms:35}") long atrasoMs,
            @Value("${app.fontes.simuladas.historico.ocorrencias-negativas:0}") int ocorrenciasNegativas,
            @Value("${app.fontes.simuladas.historico.falhas-iniciais:0}") int falhasIniciais) {
        if (atrasoMs < 0 || atrasoMs > 60_000) {
            throw new IllegalArgumentException("atraso-ms da fonte de histórico deve ficar entre 0 e 60000");
        }
        if (ocorrenciasNegativas < 0 || ocorrenciasNegativas > 100) {
            throw new IllegalArgumentException("ocorrencias-negativas deve ficar entre 0 e 100");
        }
        if (falhasIniciais < 0 || falhasIniciais > 100) {
            throw new IllegalArgumentException("falhas-iniciais da fonte de histórico deve ficar entre 0 e 100");
        }
        this.atrasoMs = atrasoMs;
        this.ocorrenciasNegativas = ocorrenciasNegativas;
        this.falhasRestantes = new AtomicInteger(falhasIniciais);
    }

    @Override
    public DadosHistorico consultar(Proposta proposta) {
        aguardar(atrasoMs);
        if (consumirFalhaConfigurada()) {
            throw new IllegalStateException("Falha transitória configurada na fonte simulada de histórico.");
        }
        String classificacao = ocorrenciasNegativas == 0
                ? "nenhuma ocorrência negativa no cenário sintético"
                : ocorrenciasNegativas + " ocorrência(s) negativa(s) no cenário sintético";
        return new DadosHistorico(
                ocorrenciasNegativas,
                NOME,
                classificacao + "; não houve consulta a birô ou cadastro real");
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
            throw new IllegalStateException("Consulta simulada de histórico interrompida pelo timeout.", ex);
        }
    }
}
