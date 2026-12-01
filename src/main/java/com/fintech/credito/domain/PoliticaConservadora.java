package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;

/** Política que limita o comprometimento a 30% da renda mensal. */
public final class PoliticaConservadora implements PoliticaCredito {

    private static final BigDecimal LIMITE = new BigDecimal("0.30");

    @Override
    public TipoPolitica tipo() {
        return TipoPolitica.CONSERVADORA;
    }

    @Override
    public BigDecimal limiteComprometimento() {
        return LIMITE;
    }

    @Override
    public ResultadoPolitica avaliar(BigDecimal rendaMensal, BigDecimal valorSolicitado, int parcelas) {
        return PoliticaAvaliacao.avaliar(tipo(), limiteComprometimento(), rendaMensal, valorSolicitado, parcelas);
    }
}
