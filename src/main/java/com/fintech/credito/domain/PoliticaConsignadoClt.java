package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;

/** Referência do Crédito do Trabalhador: até 35% da remuneração disponível. */
public final class PoliticaConsignadoClt implements PoliticaCredito {

    private static final BigDecimal LIMITE = new BigDecimal("0.35");

    @Override
    public TipoPolitica tipo() {
        return TipoPolitica.CONSIGNADO_CLT;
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
