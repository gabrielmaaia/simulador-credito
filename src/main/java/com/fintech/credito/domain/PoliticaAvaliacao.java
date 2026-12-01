package com.fintech.credito.domain;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Regras comuns das políticas; classe interna ao domínio e sem estado. */
final class PoliticaAvaliacao {

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int ESCALA_PARCELA = 2;
    private static final int ESCALA_COMPROMETIMENTO = 8;

    private PoliticaAvaliacao() {
    }

    static ResultadoPolitica avaliar(
            TipoPolitica tipo,
            BigDecimal limiteComprometimento,
            BigDecimal rendaMensal,
            BigDecimal valorSolicitado,
            int parcelas) {
        validarEntrada(rendaMensal, valorSolicitado, parcelas);

        BigDecimal quantidadeParcelas = BigDecimal.valueOf(parcelas);
        BigDecimal capacidadeTotal = rendaMensal
                .multiply(quantidadeParcelas)
                .multiply(limiteComprometimento);

        // A decisão usa a capacidade sem arredondar nem dividir na fronteira.
        StatusDecisao decisao = valorSolicitado.compareTo(capacidadeTotal) <= 0
                ? StatusDecisao.APROVADA
                : StatusDecisao.RECUSADA;

        BigDecimal parcelaEstimada = valorSolicitado.divide(
                quantidadeParcelas, ESCALA_PARCELA, RoundingMode.HALF_UP);
        BigDecimal comprometimentoRenda = valorSolicitado.divide(
                rendaMensal.multiply(quantidadeParcelas),
                ESCALA_COMPROMETIMENTO,
                RoundingMode.HALF_UP);

        String limitePercentual = limiteComprometimento
                .multiply(CEM)
                .stripTrailingZeros()
                .toPlainString() + "%";
        String baseCalculo = baseCalculo(tipo);
        String razaoDecisao = decisao == StatusDecisao.APROVADA
                ? "Aprovada: o valor solicitado respeita o limite de " + limitePercentual
                        + " " + baseCalculo + "."
                : "Recusada: o valor solicitado ultrapassa o limite de " + limitePercentual
                        + " " + baseCalculo + ".";
        String razaoCalculo = "Parcela estimada de " + parcelaEstimada.toPlainString()
                + " em " + parcelas + (parcelas == 1 ? " parcela" : " parcelas")
                + ", calculada como valor dividido pelo número de parcelas, sem juros.";

        List<String> razoes = new ArrayList<>(List.of(razaoDecisao, razaoCalculo));
        razoes.addAll(fontesDoPerfil(tipo));

        return new ResultadoPolitica(
                decisao,
                tipo,
                parcelaEstimada,
                comprometimentoRenda,
                limiteComprometimento,
                razoes);
    }

    private static String baseCalculo(TipoPolitica tipo) {
        return switch (tipo) {
            case CONSIGNADO_CLT -> "da remuneração disponível informada";
            case CONSIGNADO_SERVIDOR_FEDERAL -> "da remuneração mensal informada";
            case CONSERVADORA, FLEXIVEL -> "da renda mensal informada";
        };
    }

    private static List<String> fontesDoPerfil(TipoPolitica tipo) {
        return switch (tipo) {
            case CONSIGNADO_CLT -> List.of(
                    "Fonte: art. 30, § 1º, da Portaria MTE nº 435/2025, que limita as parcelas de "
                            + "crédito consignado a 35% da remuneração disponível no âmbito da CLT.",
                    "Ressalva: simulação ilustrativa; não consulta vínculo empregatício, descontos "
                            + "consignados já existentes, margem efetivamente usada nem custo do crédito.");
            case CONSIGNADO_SERVIDOR_FEDERAL -> List.of(
                    "Fonte: Lei nº 14.509/2022, que prevê margem total de até 45% para os servidores "
                            + "abrangidos, com 5% reservados ao cartão de crédito consignado e 5% ao "
                            + "cartão de benefício; aqui se usa até 35% para a parcela do consignado comum.",
                    "Ressalva: simulação ilustrativa; não consulta vínculo, cartões, consignações "
                            + "existentes nem margem efetivamente usada em folha.");
            case CONSERVADORA, FLEXIVEL -> List.of(
                    "Cenário didático do projeto: o percentual não é regra oficial de crédito pessoal "
                            + "nem limite universal de mercado.",
                    "Crédito responsável: a Lei nº 14.181/2021 exige avaliação responsável do consumidor, "
                            + "mas não fixa um percentual único para todo empréstimo pessoal.");
        };
    }

    private static void validarEntrada(
            BigDecimal rendaMensal, BigDecimal valorSolicitado, int parcelas) {
        exigirMonetarioValido(rendaMensal, "rendaMensal");
        exigirMonetarioValido(valorSolicitado, "valorSolicitado");
        if (parcelas < 1 || parcelas > 120) {
            throw new IllegalArgumentException("parcelas deve estar entre 1 e 120");
        }
    }

    private static void exigirMonetarioValido(BigDecimal valor, String nome) {
        if (valor == null) {
            throw new IllegalArgumentException(nome + " não pode ser nulo");
        }
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException(nome + " deve ser maior que zero");
        }
        if (valor.scale() > 2) {
            throw new IllegalArgumentException(nome + " deve ter no máximo duas casas decimais");
        }
    }
}
