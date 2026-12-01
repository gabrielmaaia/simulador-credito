package com.fintech.credito.dto;

import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.StatusProposta;
import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PropostaResponse(
        UUID id,
        String nome,
        String cpf,
        Integer idade,
        BigDecimal rendaMensal,
        BigDecimal valorSolicitado,
        Integer parcelas,
        TipoPolitica politica,
        StatusProposta status,
        Instant criadaEm,
        AvaliacaoResponse ultimaAvaliacao) {

    public static PropostaResponse from(Proposta proposta) {
        return from(proposta, null);
    }

    public static PropostaResponse from(Proposta proposta, AvaliacaoResponse ultimaAvaliacao) {
        return new PropostaResponse(
                proposta.getId(),
                proposta.getNome(),
                proposta.getCpf(),
                proposta.getIdade(),
                proposta.getRendaMensal(),
                proposta.getValorSolicitado(),
                proposta.getParcelas(),
                proposta.getPolitica(),
                proposta.getStatus(),
                proposta.getCriadaEm(),
                ultimaAvaliacao);
    }
}
