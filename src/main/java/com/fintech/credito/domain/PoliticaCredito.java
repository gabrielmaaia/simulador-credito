package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;

/**
 * Política de crédito pura, sem dependência de Spring, JPA ou integrações.
 */
public interface PoliticaCredito {

    TipoPolitica tipo();

    BigDecimal limiteComprometimento();

    ResultadoPolitica avaliar(BigDecimal rendaMensal, BigDecimal valorSolicitado, int parcelas);
}
