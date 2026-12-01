package com.fintech.credito.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.fintech.credito.dto.PropostaRequest;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.StatusProposta;
import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StatusPropostaTest {
    @Test
    void aceiteTransicionaSomenteDeAprovadaERepeticaoPermaneceAceita() {
        Proposta proposta = new Proposta(new PropostaRequest("Cliente", "00000000000", 30,
                new BigDecimal("1000.00"), new BigDecimal("100.00"), 3, TipoPolitica.CONSERVADORA), UUID.randomUUID());
        proposta.registrarAvaliacao(UUID.randomUUID(), StatusDecisao.APROVADA);
        proposta.registrarAceite();
        proposta.registrarAceite();
        assertEquals(StatusProposta.ACEITA, proposta.getStatus());
        assertTrue(proposta.pertenceAo(proposta.getClienteId()));
    }

    @Test
    void cadastroOuRecusaNaoSaoAceitosPeloMetodoDeDominio() {
        Proposta proposta = new Proposta(new PropostaRequest("Cliente", "00000000000", 30,
                new BigDecimal("1000.00"), new BigDecimal("100.00"), 3, TipoPolitica.CONSERVADORA));
        proposta.registrarAceite();
        assertEquals(StatusProposta.CADASTRADA, proposta.getStatus());
    }
}
