package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;

/** Política que limita o comprometimento a 40% da renda mensal. */
public final class PoliticaFlexivel implements PoliticaCredito {

    private static final BigDecimal LIMITE = new BigDecimal("0.40");

    @Override
    public TipoPolitica tipo() {
        return TipoPolitica.FLEXIVEL;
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
