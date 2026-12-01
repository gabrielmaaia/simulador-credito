package com.fintech.credito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fintech.credito.repository.AvaliacaoRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ANALISTA")
class AvaliacaoApiTest {

    private static final String CPF_FICTICIO = "00000000000";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Test
    void deveConsultarPropostaInicialComUltimaAvaliacaoNula() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSERVADORA", "1000.00", "900.00", 3);
        String propostaId = cadastro.path("id").asText();

        MvcResult consulta = mockMvc.perform(get("/propostas/{id}", propostaId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(propostaId))
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andReturn();

        JsonNode resposta = objectMapper.readTree(consulta.getResponse().getContentAsString());
        assertTrue(resposta.has("ultimaAvaliacao"));
        assertTrue(resposta.path("ultimaAvaliacao").isNull());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("decisoesPorPoliticaArmazenada")
    void deveAvaliarComAPoliticaArmazenadaEExporMetricas(
            String descricao,
            String politica,
            String renda,
            String valor,
            int parcelas,
            String decisao,
            String parcelaEstimada,
            String comprometimento,
            String limite) throws Exception {
        JsonNode cadastro = cadastrarProposta(politica, renda, valor, parcelas);
        String propostaId = cadastro.path("id").asText();

        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(propostaId));

        assertUuid(avaliacao.path("id").asText());
        assertEquals(propostaId, avaliacao.path("propostaId").asText());
        assertEquals(politica, avaliacao.path("politica").asText());
        assertEquals(decisao, avaliacao.path("decisao").asText());
        assertDecimalEquals(parcelaEstimada, avaliacao, "parcelaEstimada");
        assertDecimalEquals(comprometimento, avaliacao, "comprometimentoRenda");
        assertDecimalEquals(limite, avaliacao, "limiteComprometimento");
        assertTrue(avaliacao.path("razoes").isArray(), descricao);
        assertTrue(avaliacao.path("razoes").size() > 0, descricao);
        for (JsonNode razao : avaliacao.path("razoes")) {
            assertTrue(!razao.asText().isBlank(), descricao);
        }
        Instant avaliadaEm = Instant.parse(avaliacao.path("avaliadaEm").asText());
        assertEquals(0, avaliadaEm.getNano() % 1_000, "avaliadaEm deve ter precisão de microssegundos");
        assertTrue(avaliacao.path("tempoProcessamentoMs").asLong() >= 0);
    }

    @ParameterizedTest(name = "limite exato {0}")
    @MethodSource("limitesExatos")
    void deveAprovarExatamenteNoLimiteDeCadaPolitica(
            String politica, String valor, String limite) throws Exception {
        JsonNode cadastro = cadastrarProposta(politica, "1000.00", valor, 3);
        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(cadastro.path("id").asText()));

        assertEquals("APROVADA", avaliacao.path("decisao").asText());
        assertDecimalEquals(limite, avaliacao, "comprometimentoRenda");
        assertDecimalEquals(limite, avaliacao, "limiteComprometimento");
    }

    @Test
    void devePersistirAvaliacaoEGETDeveRepetirExatamenteOSnapshotDoPOST() throws Exception {
        JsonNode cadastro = cadastrarProposta("FLEXIVEL", "1000.00", "1050.00", 3);
        String propostaId = cadastro.path("id").asText();

        MvcResult post = avaliarSemBody(propostaId);
        JsonNode respostaPost = jsonDaAvaliacao(post);
        String avaliacaoId = respostaPost.path("id").asText();

        MvcResult get = mockMvc.perform(get("/avaliacoes/{id}", avaliacaoId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        JsonNode respostaGet = objectMapper.readTree(get.getResponse().getContentAsString());
        assertEquals(respostaPost, respostaGet);
        assertEquals(propostaId, respostaGet.path("propostaId").asText());
        assertNotNull(respostaGet.path("avaliadaEm").asText());
        assertTrue(respostaGet.path("razoes").size() > 0);
    }

    @Test
    void deveExibirUltimaAvaliacaoAninhadaEAtualizarStatusDaProposta() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSERVADORA", "1000.00", "1050.00", 3);
        String propostaId = cadastro.path("id").asText();
        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(propostaId));

        MvcResult consulta = mockMvc.perform(get("/propostas/{id}", propostaId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUSADA"))
                .andReturn();

        JsonNode resposta = objectMapper.readTree(consulta.getResponse().getContentAsString());
        assertEquals(avaliacao, resposta.path("ultimaAvaliacao"));
    }

    @Test
    void deveEscolherAPoliticaRegistradaQuandoPOSTNaoTemPayload() throws Exception {
        JsonNode cadastro = cadastrarProposta("FLEXIVEL", "1000.00", "1050.00", 3);

        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(cadastro.path("id").asText()));

        assertEquals("FLEXIVEL", avaliacao.path("politica").asText());
        assertEquals("APROVADA", avaliacao.path("decisao").asText());
    }

    @Test
    void deveRetornar404ParaPropostaInexistenteSemCriarAvaliacao() throws Exception {
        long quantidadeAntes = avaliacaoRepository.count();

        mockMvc.perform(post("/propostas/{id}/avaliacoes", UUID.randomUUID())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").isString())
                .andExpect(jsonPath("$.detalhes").exists());

        assertEquals(quantidadeAntes, avaliacaoRepository.count());
    }

    @Test
    void deveExporFonteLegalNosMotivosDoConsignado() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSIGNADO_CLT", "1000.00", "900.00", 3);
        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(cadastro.path("id").asText()));

        String motivos = avaliacao.path("razoes").toString();
        assertTrue(motivos.contains("Portaria MTE nº 435/2025"));
        assertTrue(motivos.contains("remuneração disponível"));
        assertEquals("CONSIGNADO_CLT", avaliacao.path("politica").asText());
    }

    @Test
    void deveExporMargemTotalDoServidorFederalNosMotivos() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSIGNADO_SERVIDOR_FEDERAL", "1000.00", "1050.00", 3);
        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(cadastro.path("id").asText()));

        String motivos = avaliacao.path("razoes").toString();
        assertTrue(motivos.contains("Lei nº 14.509/2022"));
        assertTrue(motivos.contains("45%"));
        assertEquals("APROVADA", avaliacao.path("decisao").asText());
    }

    @Test
    void deveConsultarFontesSimuladasEmParaleloEExporMetricas() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSIGNADO_CLT", "4000.00", "12000.00", 12);
        JsonNode avaliacao = jsonDaAvaliacao(avaliarSemBody(cadastro.path("id").asText()));

        assertEquals("RENDA_SIMULADA", avaliacao.path("fontes").path("fonteRenda").asText());
        assertDecimalEquals("4000.00", avaliacao.path("fontes"), "rendaConsiderada");
        assertEquals(1, avaliacao.path("fontes").path("tentativasRenda").asInt());
        assertEquals("HISTORICO_SIMULADO", avaliacao.path("fontes").path("fonteHistorico").asText());
        assertEquals(0, avaliacao.path("fontes").path("ocorrenciasNegativasHistorico").asInt());
        assertEquals(1, avaliacao.path("fontes").path("tentativasHistorico").asInt());
        assertTrue(avaliacao.path("fontes").path("tempoParaleloMs").asLong() >= 0);
        assertTrue(avaliacao.path("razoes").toString().contains("consultados em paralelo"));
        assertTrue(avaliacao.path("chaveIdempotencia").isTextual());
    }

    @Test
    void mesmaChaveNaMesmaPropostaDeveReproduzirSnapshotSemNovaAvaliacao() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSERVADORA", "1000.00", "900.00", 3);
        String propostaId = cadastro.path("id").asText();
        String chave = "replay-" + UUID.randomUUID();
        long antes = avaliacaoRepository.count();

        JsonNode primeira = jsonDaAvaliacao(avaliarComChave(propostaId, chave));
        JsonNode repetida = jsonDaAvaliacao(avaliarComChave(propostaId, chave));

        assertEquals(primeira, repetida);
        assertEquals(antes + 1, avaliacaoRepository.count());
    }

    @Test
    void mesmaChaveEmOutraPropostaDeveRetornar409SemCriarAvaliacao() throws Exception {
        JsonNode primeiraProposta = cadastrarProposta("CONSERVADORA", "1000.00", "900.00", 3);
        JsonNode segundaProposta = cadastrarProposta("FLEXIVEL", "1000.00", "900.00", 3);
        String chave = "conflito-" + UUID.randomUUID();
        assertEquals(201, avaliarComChave(primeiraProposta.path("id").asText(), chave)
                .getResponse().getStatus());
        long antes = avaliacaoRepository.count();

        mockMvc.perform(post("/propostas/{id}/avaliacoes", segundaProposta.path("id").asText())
                        .header("Idempotency-Key", chave)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CHAVE_IDEMPOTENCIA_CONFLITANTE"));

        assertEquals(antes, avaliacaoRepository.count());
    }

    @Test
    void deveExigirChaveIdempotenteNaAvaliacao() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSERVADORA", "1000.00", "900.00", 3);
        mockMvc.perform(post("/propostas/{id}/avaliacoes", cadastro.path("id").asText())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CHAVE_IDEMPOTENCIA_OBRIGATORIA"));
    }

    @Test
    void deveRetornar404ComCodigoProprioParaAvaliacaoInexistente() throws Exception {
        mockMvc.perform(get("/avaliacoes/{id}", UUID.randomUUID())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").value("AVALIACAO_NAO_ENCONTRADA"))
                .andExpect(jsonPath("$.caminho").value(org.hamcrest.Matchers.containsString("/avaliacoes/")));
    }

    @Test
    void deveRejeitarUuidMalformadoAoConsultarAvaliacao() throws Exception {
        mockMvc.perform(get("/avaliacoes/{id}", "abc")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                .andExpect(jsonPath("$.caminho").value("/avaliacoes/abc"));
    }

    @Test
    void deveRejeitarUuidMalformadoAoCriarAvaliacao() throws Exception {
        mockMvc.perform(post("/propostas/{id}/avaliacoes", "abc")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                .andExpect(jsonPath("$.caminho").value("/propostas/abc/avaliacoes"));
    }

    @Test
    void deveCriarNovoSnapshotAoRepetirPOSTESeguirPreservandoOSnapshotAnterior() throws Exception {
        JsonNode cadastro = cadastrarProposta("CONSERVADORA", "1000.00", "900.00", 3);
        String propostaId = cadastro.path("id").asText();

        JsonNode primeira = jsonDaAvaliacao(avaliarSemBody(propostaId));
        String primeiraId = primeira.path("id").asText();

        JsonNode segunda = jsonDaAvaliacao(avaliarSemBody(propostaId));
        assertNotEquals(primeiraId, segunda.path("id").asText());

        MvcResult consultaPrimeira = mockMvc.perform(get("/avaliacoes/{id}", primeiraId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(primeira,
                objectMapper.readTree(consultaPrimeira.getResponse().getContentAsString()));
    }

    private JsonNode cadastrarProposta(
            String politica, String renda, String valor, int parcelas) throws Exception {
        ObjectNode proposta = objectMapper.createObjectNode();
        proposta.put("nome", "Pessoa Ficticia");
        proposta.put("cpf", CPF_FICTICIO);
        proposta.put("idade", 35);
        proposta.put("rendaMensal", new BigDecimal(renda));
        proposta.put("valorSolicitado", new BigDecimal(valor));
        proposta.put("parcelas", parcelas);
        proposta.put("politica", politica);

        MvcResult cadastro = mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(cadastro.getResponse().getContentAsString());
    }

    private MvcResult avaliarSemBody(String propostaId) throws Exception {
        return avaliarComChave(propostaId, UUID.randomUUID().toString());
    }

    private MvcResult avaliarComChave(String propostaId, String chave) throws Exception {
        return mockMvc.perform(post("/propostas/{id}/avaliacoes", propostaId)
                        .header("Idempotency-Key", chave)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        org.hamcrest.Matchers.matchesPattern("/avaliacoes/[0-9a-fA-F-]{36}")))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.propostaId").value(propostaId))
                .andExpect(jsonPath("$.avaliadaEm").isString())
                .andExpect(jsonPath("$.tempoProcessamentoMs").isNumber())
                .andReturn();
    }

    private JsonNode jsonDaAvaliacao(MvcResult resultado) throws Exception {
        JsonNode avaliacao = objectMapper.readTree(resultado.getResponse().getContentAsString());
        assertUuid(avaliacao.path("id").asText());
        assertUuid(avaliacao.path("propostaId").asText());
        return avaliacao;
    }

    private static void assertUuid(String valor) {
        assertTrue(valor != null && !valor.isBlank());
        UUID.fromString(valor);
    }

    private static void assertDecimalEquals(String esperado, JsonNode resposta, String campo) {
        assertTrue(resposta.hasNonNull(campo), campo);
        assertEquals(0, new BigDecimal(esperado).compareTo(resposta.path(campo).decimalValue()), campo);
    }

    private static Stream<Arguments> decisoesPorPoliticaArmazenada() {
        return Stream.of(
                Arguments.of("conservadora aprova no 30%", "CONSERVADORA",
                        "1000.00", "900.00", 3, "APROVADA", "300.00", "0.30000000", "0.30"),
                Arguments.of("conservadora recusa em 35%", "CONSERVADORA",
                        "1000.00", "1050.00", 3, "RECUSADA", "350.00", "0.35000000", "0.30"),
                Arguments.of("flexível aprova em 35%", "FLEXIVEL",
                        "1000.00", "1050.00", 3, "APROVADA", "350.00", "0.35000000", "0.40"),
                Arguments.of("flexível recusa acima de 40%", "FLEXIVEL",
                        "1000.00", "1200.01", 3, "RECUSADA", "400.00", "0.40000333", "0.40"),
                Arguments.of("consignado CLT aprova no 35%", "CONSIGNADO_CLT",
                        "1000.00", "1050.00", 3, "APROVADA", "350.00", "0.35000000", "0.35"),
                Arguments.of("consignado CLT recusa acima de 35%", "CONSIGNADO_CLT",
                        "1000.00", "1050.01", 3, "RECUSADA", "350.00", "0.35000333", "0.35"),
                Arguments.of("servidor federal usa 35% da parcela comum", "CONSIGNADO_SERVIDOR_FEDERAL",
                        "1000.00", "1050.00", 3, "APROVADA", "350.00", "0.35000000", "0.35"));
    }

    private static Stream<Arguments> limitesExatos() {
        return Stream.of(
                Arguments.of("CONSERVADORA", "900.00", "0.30"),
                Arguments.of("FLEXIVEL", "1200.00", "0.40"),
                Arguments.of("CONSIGNADO_CLT", "1050.00", "0.35"),
                Arguments.of("CONSIGNADO_SERVIDOR_FEDERAL", "1050.00", "0.35"));
    }
}
