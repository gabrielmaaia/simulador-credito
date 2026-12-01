package com.fintech.credito.cliente.dto;
import com.fintech.credito.dto.AvaliacaoResponse;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.StatusProposta;
import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
public record ClientePropostaResponse(UUID id, String nome, Integer idade, BigDecimal valorSolicitado,
        Integer parcelas, TipoPolitica politica, StatusProposta status, Instant criadaEm,
        AvaliacaoResponse ultimaAvaliacao) {
    public static ClientePropostaResponse from(Proposta p, AvaliacaoResponse a) {
        return new ClientePropostaResponse(p.getId(), p.getNome(), p.getIdade(), p.getValorSolicitado(),
                p.getParcelas(), p.getPolitica(), p.getStatus(), p.getCriadaEm(), a);
    }
}
