package com.fintech.credito.fontes;

import java.util.Objects;

public record ConsultaFonte<T>(T dados, int tentativas, long duracaoMs) {
    public ConsultaFonte {
        Objects.requireNonNull(dados, "dados não podem ser nulos");
        if (tentativas < 1) {
            throw new IllegalArgumentException("tentativas deve ser ao menos 1");
        }
        if (duracaoMs < 0) {
            throw new IllegalArgumentException("duracaoMs não pode ser negativo");
        }
    }

    public boolean recuperadaAposRetry() {
        return tentativas > 1;
    }
}
