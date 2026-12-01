package com.fintech.credito.dto;

import com.fintech.credito.domain.StatusDecisao;
import com.fintech.credito.model.Avaliacao;
import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AvaliacaoResponse(
        UUID id,
        UUID propostaId,
        TipoPolitica politica,
        StatusDecisao decisao,
        BigDecimal parcelaEstimada,
        BigDecimal comprometimentoRenda,
        BigDecimal limiteComprometimento,
        List<String> razoes,
        Instant avaliadaEm,
        long tempoProcessamentoMs,
        String chaveIdempotencia,
        FontesAvaliacaoResponse fontes) {

    public AvaliacaoResponse {
        razoes = List.copyOf(razoes);
    }

    public static AvaliacaoResponse from(Avaliacao avaliacao) {
        return new AvaliacaoResponse(
                avaliacao.getId(),
                avaliacao.getPropostaId(),
                avaliacao.getPolitica(),
                avaliacao.getDecisao(),
                avaliacao.getParcelaEstimada(),
                avaliacao.getComprometimentoRenda(),
                avaliacao.getLimiteComprometimento(),
                avaliacao.getRazoes(),
                avaliacao.getAvaliadaEm(),
                avaliacao.getTempoProcessamentoMs(),
                avaliacao.getChaveIdempotencia(),
                new FontesAvaliacaoResponse(
                        avaliacao.getFonteRenda(),
                        avaliacao.getRendaConsiderada(),
                        avaliacao.getTentativasRenda(),
                        avaliacao.getTempoRendaMs(),
                        avaliacao.getTentativasRenda() > 1,
                        avaliacao.getFonteHistorico(),
                        avaliacao.getOcorrenciasNegativasHistorico(),
                        avaliacao.getTentativasHistorico(),
                        avaliacao.getTempoHistoricoMs(),
                        avaliacao.getTentativasHistorico() > 1,
                        avaliacao.getTempoFontesMs()));
    }
}
