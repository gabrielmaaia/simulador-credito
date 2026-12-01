package com.fintech.credito.fontes;

import java.util.Objects;

public record DadosFontesAvaliacao(
        ConsultaFonte<DadosRenda> renda,
        ConsultaFonte<DadosHistorico> historico,
        long tempoParaleloMs) {
    public DadosFontesAvaliacao {
        Objects.requireNonNull(renda, "renda não pode ser nula");
        Objects.requireNonNull(historico, "historico não pode ser nulo");
        if (tempoParaleloMs < 0) {
            throw new IllegalArgumentException("tempoParaleloMs não pode ser negativo");
        }
    }
}
