package com.fintech.credito.dto;

import java.math.BigDecimal;

public record FontesAvaliacaoResponse(
        String fonteRenda,
        BigDecimal rendaConsiderada,
        int tentativasRenda,
        long tempoRendaMs,
        boolean rendaRecuperadaAposRetry,
        String fonteHistorico,
        int ocorrenciasNegativasHistorico,
        int tentativasHistorico,
        long tempoHistoricoMs,
        boolean historicoRecuperadoAposRetry,
        long tempoParaleloMs) {
}
