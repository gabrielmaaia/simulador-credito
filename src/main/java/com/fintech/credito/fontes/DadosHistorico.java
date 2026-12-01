package com.fintech.credito.fontes;

import java.util.Objects;

public record DadosHistorico(int ocorrenciasNegativas, String fonte, String descricao) {
    public DadosHistorico {
        if (ocorrenciasNegativas < 0) {
            throw new IllegalArgumentException("ocorrenciasNegativas não pode ser negativo");
        }
        Objects.requireNonNull(fonte, "fonte não pode ser nula");
        Objects.requireNonNull(descricao, "descricao não pode ser nula");
    }
}
