package com.fintech.credito;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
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
class PropostaApiTest {

    private static final AtomicLong SEQUENCIAL_CPF = new AtomicLong(100_000_000L);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void deveCadastrarPropostaEDevolverLocationEStatusCadastrada() throws Exception {
        ObjectNode proposta = propostaValida();

        MvcResult resultado = mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        org.hamcrest.Matchers.matchesPattern("/propostas/[0-9a-fA-F-]{36}")))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andExpect(jsonPath("$.nome").value(proposta.path("nome").asText()))
                .andExpect(jsonPath("$.cpf").value(proposta.path("cpf").asText()))
                .andExpect(jsonPath("$.idade").value(proposta.path("idade").asInt()))
                .andExpect(jsonPath("$.rendaMensal").value(2500.00))
                .andExpect(jsonPath("$.valorSolicitado").value(12000.00))
                .andExpect(jsonPath("$.parcelas").value(proposta.path("parcelas").asInt()))
                .andExpect(jsonPath("$.politica").value(proposta.path("politica").asText()))
                .andExpect(jsonPath("$.criadaEm").isString())
                .andReturn();

        JsonNode resposta = objectMapper.readTree(resultado.getResponse().getContentAsString());
        String id = resposta.path("id").asText();
        assertDoesNotThrow(() -> UUID.fromString(id));
        assertTrue(resposta.hasNonNull("criadaEm"));
        assertFalse(resposta.path("criadaEm").asText().isBlank());

        String location = resultado.getResponse().getHeader(HttpHeaders.LOCATION);
        assertEquals("/propostas/" + id, location);
    }

    @Test
    void deveConsultarPropostaCadastradaComOsMesmosValores() throws Exception {
        ObjectNode proposta = propostaValida();

        MvcResult cadastro = mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode respostaCadastro = objectMapper.readTree(cadastro.getResponse().getContentAsString());
        String id = respostaCadastro.path("id").asText();
        String criadaEm = respostaCadastro.path("criadaEm").asText();

        MvcResult consulta = mockMvc.perform(get("/propostas/{id}", id)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andExpect(jsonPath("$.nome").value(proposta.path("nome").asText()))
                .andExpect(jsonPath("$.cpf").value(proposta.path("cpf").asText()))
                .andExpect(jsonPath("$.idade").value(proposta.path("idade").asInt()))
                .andExpect(jsonPath("$.parcelas").value(proposta.path("parcelas").asInt()))
                .andExpect(jsonPath("$.politica").value(proposta.path("politica").asText()))
                .andExpect(jsonPath("$.criadaEm").value(criadaEm))
                .andReturn();

        JsonNode respostaConsulta = objectMapper.readTree(consulta.getResponse().getContentAsString());
        assertEquals(0, respostaConsulta.path("rendaMensal").decimalValue()
                .compareTo(proposta.path("rendaMensal").decimalValue()));
        assertEquals(0, respostaConsulta.path("valorSolicitado").decimalValue()
                .compareTo(proposta.path("valorSolicitado").decimalValue()));
    }

    @Test
    void deveDevolverErroApiAoConsultarPropostaInexistente() throws Exception {
        mockMvc.perform(get("/propostas/{id}", UUID.randomUUID())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.codigo").isString())
                .andExpect(jsonPath("$.mensagem").isString())
                .andExpect(jsonPath("$.caminho").value(org.hamcrest.Matchers.containsString("/propostas/")))
                .andExpect(jsonPath("$.detalhes").exists());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requisicoesInvalidas")
    void deveRejeitarRequisicoesInvalidasComErroApi(
            String descricao, ObjectNode proposta, String codigoEsperado) throws Exception {
        mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value(codigoEsperado))
                .andExpect(jsonPath("$.mensagem").isString())
                .andExpect(jsonPath("$.caminho").value("/propostas"))
                .andExpect(jsonPath("$.detalhes").exists());
    }

    @Test
    void deveRejeitarUuidMalformadoComRequisicaoInvalida() throws Exception {
        mockMvc.perform(get("/propostas/{id}", "uuid-invalido")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                .andExpect(jsonPath("$.mensagem").isString())
                .andExpect(jsonPath("$.caminho").value("/propostas/uuid-invalido"))
                .andExpect(jsonPath("$.detalhes").exists());
    }

    @Test
    void deveExplicarQueAIdadeMinimaEhDeDezoitoAnos() throws Exception {
        ObjectNode proposta = propostaValida();
        proposta.put("idade", 17);

        mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.detalhes[0]",
                        org.hamcrest.Matchers.containsString("18 anos")));
    }

    @Test
    void deveExporHealthComoUp() throws Exception {
        mockMvc.perform(get("/actuator/health").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void deveExporIndiceDoSwagger() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
    }

    @Test
    void documentacaoOpenApiDeveConterRecursosDePropostasEAvaliacoes() throws Exception {
        MvcResult resultado = mockMvc.perform(get("/v3/api-docs")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        JsonNode documentacao = objectMapper.readTree(resultado.getResponse().getContentAsString());
        JsonNode caminhos = documentacao.path("paths");

        assertTrue(caminhos.has("/propostas"));
        assertTrue(caminhos.has("/propostas/{id}"));
        // O health e testado diretamente; nao e exposto no OpenAPI por padrao.
        assertEquals(9, caminhos.size());
        assertTrue(caminhos.has("/auth/registrar"));
        assertTrue(caminhos.has("/auth/login"));
        assertTrue(caminhos.has("/cliente/propostas"));
        assertTrue(caminhos.has("/cliente/propostas/{id}"));
        assertTrue(caminhos.has("/cliente/propostas/{id}/aceite"));
        assertTrue(caminhos.path("/propostas").path("post").path("responses").has("201"));
        assertTrue(caminhos.has("/propostas/{id}/avaliacoes"));
        assertTrue(caminhos.path("/propostas/{id}/avaliacoes").has("post"));
        assertTrue(caminhos.path("/propostas/{id}/avaliacoes").path("post")
                .path("responses").has("201"));
        assertTrue(caminhos.has("/avaliacoes/{id}"));
        assertTrue(caminhos.path("/avaliacoes/{id}").has("get"));
        assertTrue(caminhos.path("/avaliacoes/{id}").path("get")
                .path("responses").has("200"));
        assertFalse(caminhos.has("/propostas/{id}/aval"));
    }

    @Test
    void endpointAbreviadoDeAvaliacaoContinuaInexistente() throws Exception {
        mockMvc.perform(post("/propostas/{id}/aval", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
    }

    private static Stream<Arguments> requisicoesInvalidas() {
        ObjectNode nomeInvalido = propostaValida();
        nomeInvalido.put("nome", " ");

        ObjectNode cpfInvalido = propostaValida();
        cpfInvalido.put("cpf", "123");

        ObjectNode idadeInvalida = propostaValida();
        idadeInvalida.put("idade", 17);

        ObjectNode rendaInvalida = propostaValida();
        rendaInvalida.put("rendaMensal", new BigDecimal("0.00"));

        ObjectNode valorInvalido = propostaValida();
        valorInvalido.put("valorSolicitado", new BigDecimal("0.00"));

        ObjectNode parcelasInvalidas = propostaValida();
        parcelasInvalidas.put("parcelas", 121);

        ObjectNode politicaInvalida = propostaValida();
        politicaInvalida.put("politica", "AGRESSIVA");

        return Stream.of(
                Arguments.of("nome em branco", nomeInvalido, "VALIDACAO"),
                Arguments.of("cpf fora do formato", cpfInvalido, "VALIDACAO"),
                Arguments.of("idade abaixo do minimo", idadeInvalida, "VALIDACAO"),
                Arguments.of("renda abaixo do minimo", rendaInvalida, "VALIDACAO"),
                Arguments.of("valor abaixo do minimo", valorInvalido, "VALIDACAO"),
                Arguments.of("parcelas acima do maximo", parcelasInvalidas, "VALIDACAO"),
                Arguments.of("politica desconhecida", politicaInvalida, "REQUISICAO_INVALIDA"));
    }

    private static ObjectNode propostaValida() {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode proposta = mapper.createObjectNode();
        proposta.put("nome", "Maria da Silva");
        proposta.put("cpf", cpfFicticioUnico());
        proposta.put("idade", 35);
        proposta.put("rendaMensal", new BigDecimal("2500.00"));
        proposta.put("valorSolicitado", new BigDecimal("12000.00"));
        proposta.put("parcelas", 24);
        proposta.put("politica", "CONSERVADORA");
        return proposta;
    }

    private static String cpfFicticioUnico() {
        String base = String.format("%09d", SEQUENCIAL_CPF.getAndIncrement() % 1_000_000_000L);
        int primeiroDigito = calcularDigitoCpf(base, 10);
        int segundoDigito = calcularDigitoCpf(base + primeiroDigito, 11);
        return base + primeiroDigito + segundoDigito;
    }

    private static int calcularDigitoCpf(String cpfParcial, int pesoInicial) {
        int soma = 0;
        for (int indice = 0; indice < cpfParcial.length(); indice++) {
            soma += Character.digit(cpfParcial.charAt(indice), 10) * (pesoInicial - indice);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
