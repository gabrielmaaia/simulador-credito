package com.fintech.credito.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PoliticaCreditoTest {

    @ParameterizedTest(name = "{0} aprova exatamente no limite")
    @MethodSource("casosExatamenteNoLimite")
    void deveAprovarExatamenteNoLimite(
            String descricao,
            PoliticaCredito politica,
            BigDecimal renda,
            BigDecimal valor,
            int parcelas,
            BigDecimal limiteEsperado) {
        ResultadoPolitica resultado = politica.avaliar(renda, valor, parcelas);

        assertEquals(StatusDecisao.APROVADA, resultado.decisao());
        assertEquals(0, resultado.limiteComprometimento().compareTo(limiteEsperado));
        assertEquals(0, resultado.politica().compareTo(politica.tipo()));
        assertEquals(0, resultado.comprometimentoRenda()
                .compareTo(limiteEsperado.setScale(8, RoundingMode.UNNECESSARY)));
    }

    @ParameterizedTest(name = "{0} recusa um centavo acima")
    @MethodSource("casosUmCentavoAcima")
    void deveRecusarUmCentavoAcimaDoLimite(
            String descricao, PoliticaCredito politica, BigDecimal renda, BigDecimal valor, int parcelas) {
        ResultadoPolitica resultado = politica.avaliar(renda, valor, parcelas);

        assertEquals(StatusDecisao.RECUSADA, resultado.decisao());
        assertEquals(0, resultado.comprometimentoRenda().compareTo(
                new BigDecimal(descricao.equals("conservadora") ? "0.30000333" : "0.40000333")));
    }

    @Test
    void deveDivergirParaPropostaComTrintaECincoPorCento() {
        BigDecimal renda = new BigDecimal("1000.00");
        BigDecimal valor = new BigDecimal("1050.00");

        ResultadoPolitica conservadora = new PoliticaConservadora().avaliar(renda, valor, 3);
        ResultadoPolitica flexivel = new PoliticaFlexivel().avaliar(renda, valor, 3);

        assertEquals(StatusDecisao.RECUSADA, conservadora.decisao());
        assertEquals(StatusDecisao.APROVADA, flexivel.decisao());
        assertEquals(0, conservadora.comprometimentoRenda().compareTo(new BigDecimal("0.35000000")));
        assertEquals(0, flexivel.comprometimentoRenda().compareTo(new BigDecimal("0.35000000")));
    }

    @Test
    void deveArredondarParcelaEmDuasEComprometimentoEmOitoCasas() {
        ResultadoPolitica resultado = new PoliticaConservadora().avaliar(
                new BigDecimal("1000.00"), new BigDecimal("100.00"), 3);

        assertEquals(0, resultado.parcelaEstimada().compareTo(new BigDecimal("33.33")));
        assertEquals(0, resultado.comprometimentoRenda().compareTo(new BigDecimal("0.03333333")));
        assertEquals(StatusDecisao.APROVADA, resultado.decisao());
    }

    @ParameterizedTest(name = "metadados {0}")
    @MethodSource("politicasESeusLimites")
    void deveExporTipoELimite(
            String descricao, PoliticaCredito politica, TipoPolitica tipo, BigDecimal limite) {
        assertEquals(tipo, politica.tipo());
        assertEquals(0, politica.limiteComprometimento().compareTo(limite));
    }

    @ParameterizedTest(name = "entrada inválida: {0}")
    @MethodSource("entradasInvalidas")
    void deveRejeitarEntradasInvalidas(
            String descricao, BigDecimal renda, BigDecimal valor, int parcelas) {
        assertThrows(IllegalArgumentException.class,
                () -> new PoliticaConservadora().avaliar(renda, valor, parcelas));
    }

    @Test
    void deveExplicarDecisaoDidaticaComLimiteESemJuros() {
        ResultadoPolitica resultado = new PoliticaFlexivel().avaliar(
                new BigDecimal("1000.00"), new BigDecimal("1200.00"), 3);

        assertEquals(4, resultado.razoes().size());
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("40%")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("sem juros")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("didático")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("14.181/2021")));
    }

    @Test
    void deveCitarPortariaDoConsignadoCltEUsarRemuneracaoDisponivel() {
        ResultadoPolitica resultado = new PoliticaConsignadoClt().avaliar(
                new BigDecimal("1000.00"), new BigDecimal("1050.00"), 3);

        assertEquals(StatusDecisao.APROVADA, resultado.decisao());
        assertEquals(0, resultado.limiteComprometimento().compareTo(new BigDecimal("0.35")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("Portaria MTE nº 435/2025")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("remuneração disponível")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("não consulta vínculo")));
    }

    @Test
    void deveCitarMargemTotalDoServidorFederalComReservaDeCartoes() {
        ResultadoPolitica resultado = new PoliticaConsignadoServidorFederal().avaliar(
                new BigDecimal("1000.00"), new BigDecimal("1200.00"), 3);

        assertEquals(StatusDecisao.RECUSADA, resultado.decisao());
        assertEquals(0, resultado.limiteComprometimento().compareTo(new BigDecimal("0.35")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("Lei nº 14.509/2022")));
        assertTrue(resultado.razoes().stream().anyMatch(razao -> razao.contains("45%")));
    }

    @Test
    void deveCopiarEProtegerListaDeRazoes() {
        List<String> razoesOriginais = new ArrayList<>(List.of("motivo inicial"));
        ResultadoPolitica resultado = new ResultadoPolitica(
                StatusDecisao.APROVADA,
                TipoPolitica.CONSERVADORA,
                new BigDecimal("10.00"),
                new BigDecimal("0.10"),
                new BigDecimal("0.30"),
                razoesOriginais);

        razoesOriginais.add("motivo posterior");

        assertEquals(List.of("motivo inicial"), resultado.razoes());
        assertFalse(resultado.razoes() == razoesOriginais);
        assertThrows(UnsupportedOperationException.class,
                () -> resultado.razoes().add("não permitido"));
    }

    private static Stream<Arguments> casosExatamenteNoLimite() {
        BigDecimal rendaAlta = new BigDecimal("9999999999999999.00");
        BigDecimal valorAlto = rendaAlta
                .multiply(BigDecimal.valueOf(120))
                .multiply(new BigDecimal("0.40"))
                .setScale(2, RoundingMode.UNNECESSARY);

        return Stream.of(
                Arguments.of("conservadora", new PoliticaConservadora(),
                        new BigDecimal("1000.00"), new BigDecimal("900.00"), 3,
                        new BigDecimal("0.30")),
                Arguments.of("flexível", new PoliticaFlexivel(),
                        new BigDecimal("1000.00"), new BigDecimal("1200.00"), 3,
                        new BigDecimal("0.40")),
                Arguments.of("uma parcela", new PoliticaConservadora(),
                        new BigDecimal("1000000.00"), new BigDecimal("300000.00"), 1,
                        new BigDecimal("0.30")),
                Arguments.of("valor alto", new PoliticaFlexivel(),
                        rendaAlta, valorAlto, 120, new BigDecimal("0.40")));
    }

    private static Stream<Arguments> casosUmCentavoAcima() {
        return Stream.of(
                Arguments.of("conservadora", new PoliticaConservadora(),
                        new BigDecimal("1000.00"), new BigDecimal("900.01"), 3),
                Arguments.of("flexível", new PoliticaFlexivel(),
                        new BigDecimal("1000.00"), new BigDecimal("1200.01"), 3));
    }

    private static Stream<Arguments> politicasESeusLimites() {
        return Stream.of(
                Arguments.of("conservadora", new PoliticaConservadora(),
                        TipoPolitica.CONSERVADORA, new BigDecimal("0.30")),
                Arguments.of("flexível", new PoliticaFlexivel(),
                        TipoPolitica.FLEXIVEL, new BigDecimal("0.40")),
                Arguments.of("consignado CLT", new PoliticaConsignadoClt(),
                        TipoPolitica.CONSIGNADO_CLT, new BigDecimal("0.35")),
                Arguments.of("consignado servidor federal", new PoliticaConsignadoServidorFederal(),
                        TipoPolitica.CONSIGNADO_SERVIDOR_FEDERAL, new BigDecimal("0.35")));
    }

    private static Stream<Arguments> entradasInvalidas() {
        return Stream.of(
                Arguments.of("renda nula", null, new BigDecimal("100.00"), 3),
                Arguments.of("valor nulo", new BigDecimal("1000.00"), null, 3),
                Arguments.of("renda zero", new BigDecimal("0.00"), new BigDecimal("100.00"), 3),
                Arguments.of("valor zero", new BigDecimal("1000.00"), new BigDecimal("0.00"), 3),
                Arguments.of("renda negativa", new BigDecimal("-1.00"), new BigDecimal("100.00"), 3),
                Arguments.of("valor negativo", new BigDecimal("1000.00"), new BigDecimal("-1.00"), 3),
                Arguments.of("renda com três casas", new BigDecimal("1000.001"), new BigDecimal("100.00"), 3),
                Arguments.of("valor com três casas", new BigDecimal("1000.00"), new BigDecimal("100.001"), 3),
                Arguments.of("parcelas zero", new BigDecimal("1000.00"), new BigDecimal("100.00"), 0),
                Arguments.of("parcelas acima de cento e vinte", new BigDecimal("1000.00"), new BigDecimal("100.00"), 121));
    }
}
