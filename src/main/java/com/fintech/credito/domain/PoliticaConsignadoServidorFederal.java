package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;

/**
 * Referência da margem para empréstimo consignado comum no regime federal,
 * considerada isoladamente das reservas de cartão e de outras consignações.
 */
public final class PoliticaConsignadoServidorFederal implements PoliticaCredito {

    private static final BigDecimal LIMITE_PARCELA_COMUM = new BigDecimal("0.35");

    @Override
    public TipoPolitica tipo() {
        return TipoPolitica.CONSIGNADO_SERVIDOR_FEDERAL;
    }

    @Override
    public BigDecimal limiteComprometimento() {
        return LIMITE_PARCELA_COMUM;
    }

    @Override
    public ResultadoPolitica avaliar(BigDecimal rendaMensal, BigDecimal valorSolicitado, int parcelas) {
        return PoliticaAvaliacao.avaliar(tipo(), limiteComprometimento(), rendaMensal, valorSolicitado, parcelas);
    }
}
