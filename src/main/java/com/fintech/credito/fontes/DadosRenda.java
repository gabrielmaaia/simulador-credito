package com.fintech.credito.fontes;

import java.math.BigDecimal;
import java.util.Objects;

public record DadosRenda(BigDecimal rendaMensal, String fonte, String descricao) {
    public DadosRenda {
        Objects.requireNonNull(rendaMensal, "rendaMensal não pode ser nula");
        Objects.requireNonNull(fonte, "fonte não pode ser nula");
        Objects.requireNonNull(descricao, "descricao não pode ser nula");
        if (rendaMensal.signum() <= 0) {
            throw new IllegalArgumentException("A fonte de renda deve retornar valor positivo");
        }
    }
}
