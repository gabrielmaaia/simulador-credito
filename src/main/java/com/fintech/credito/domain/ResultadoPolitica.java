package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Resultado de uma avaliação de crédito, com os valores exibidos e as razões da decisão.
 */
public record ResultadoPolitica(
        StatusDecisao decisao,
        TipoPolitica politica,
        BigDecimal parcelaEstimada,
        BigDecimal comprometimentoRenda,
        BigDecimal limiteComprometimento,
        List<String> razoes) {

    public ResultadoPolitica {
        decisao = exigirNaoNulo(decisao, "decisao");
        politica = exigirNaoNulo(politica, "politica");
        parcelaEstimada = exigirNaoNulo(parcelaEstimada, "parcelaEstimada");
        comprometimentoRenda = exigirNaoNulo(comprometimentoRenda, "comprometimentoRenda");
        limiteComprometimento = exigirNaoNulo(limiteComprometimento, "limiteComprometimento");
        razoes = copiarRazoes(razoes);
    }

    private static <T> T exigirNaoNulo(T valor, String nome) {
        if (valor == null) {
            throw new IllegalArgumentException(nome + " não pode ser nulo");
        }
        return valor;
    }

    private static List<String> copiarRazoes(List<String> razoes) {
        exigirNaoNulo(razoes, "razoes");
        for (String razao : razoes) {
            exigirNaoNulo(razao, "razao");
        }
        return List.copyOf(razoes);
    }

    public ResultadoPolitica comRazao(String razao) {
        List<String> novasRazoes = new ArrayList<>(razoes);
        novasRazoes.add(exigirNaoNulo(razao, "razao"));
        return new ResultadoPolitica(decisao, politica, parcelaEstimada,
                comprometimentoRenda, limiteComprometimento, novasRazoes);
    }

    public ResultadoPolitica recusarComRazao(String razao) {
        List<String> novasRazoes = new ArrayList<>(razoes);
        novasRazoes.add(exigirNaoNulo(razao, "razao"));
        return new ResultadoPolitica(StatusDecisao.RECUSADA, politica, parcelaEstimada,
                comprometimentoRenda, limiteComprometimento, novasRazoes);
    }
}
