package com.fintech.credito;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
class ClientePropostaApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    /** Proposta com parcela de 20% da renda: aprovada pela política CONSERVADORA (limite 30%). */
    private static final String PROPOSTA_APROVAVEL = "{\"nome\":\"Cliente A\",\"cpf\":\"00000000000\","
            + "\"idade\":30,\"rendaMensal\":5000.00,\"valorSolicitado\":12000.00,\"parcelas\":12,"
            + "\"politica\":\"CONSERVADORA\"}";

    /** Proposta com parcela de 40% da renda: recusada pela política CONSERVADORA. */
    private static final String PROPOSTA_RECUSAVEL = "{\"nome\":\"Cliente A\",\"cpf\":\"00000000000\","
            + "\"idade\":30,\"rendaMensal\":1000.00,\"valorSolicitado\":400.00,\"parcelas\":1,"
            + "\"politica\":\"CONSERVADORA\"}";

    private RequestPostProcessor cliente(UUID id) {
        return jwt().jwt(j -> j.subject(id.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"));
    }

    private RequestPostProcessor analista() {
        return jwt().jwt(j -> j.subject(UUID.randomUUID().toString()).claim("role", "ANALISTA"))
                .authorities(new SimpleGrantedAuthority("ROLE_ANALISTA"));
    }

    private UUID criarProposta(UUID titular, String corpo) throws Exception {
        String json = mvc.perform(post("/cliente/propostas").with(cliente(titular))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andExpect(jsonPath("$.politica").value("CONSERVADORA"))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(mapper.readTree(json).path("id").asText());
    }

    private void avaliar(UUID propostaId) throws Exception {
        mvc.perform(post("/propostas/" + propostaId + "/avaliacoes").with(analista())
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isCreated());
    }

    @Test
    void clienteListaSomenteSuasPropostas() throws Exception {
        UUID titular = UUID.randomUUID();
        criarProposta(titular, PROPOSTA_APROVAVEL);
        mvc.perform(get("/cliente/propostas").with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(get("/cliente/propostas").with(cliente(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void propostaDeOutroTitularResponde404SemVazarExistencia() throws Exception {
        UUID propostaId = criarProposta(UUID.randomUUID(), PROPOSTA_APROVAVEL);
        mvc.perform(get("/cliente/propostas/" + propostaId).with(cliente(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROPOSTA_NAO_ENCONTRADA"));
        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void propostaCadastradaAindaNaoPodeSerAceita() throws Exception {
        UUID titular = UUID.randomUUID();
        UUID propostaId = criarProposta(titular, PROPOSTA_APROVAVEL);
        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PROPOSTA_NAO_APROVADA"));
        mvc.perform(get("/cliente/propostas/" + propostaId).with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andExpect(jsonPath("$.ultimaAvaliacao").doesNotExist());
    }

    @Test
    void propostaAprovadaPodeSerAceitaEPassaParaAceita() throws Exception {
        UUID titular = UUID.randomUUID();
        UUID propostaId = criarProposta(titular, PROPOSTA_APROVAVEL);
        avaliar(propostaId);

        mvc.perform(get("/cliente/propostas/" + propostaId).with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADA"))
                .andExpect(jsonPath("$.ultimaAvaliacao.decisao").value("APROVADA"));

        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEITA"));

        mvc.perform(get("/cliente/propostas").with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACEITA"));
    }

    @Test
    void aceiteRepetidoMantemEstadoAceitaSemDuplicarEfeito() throws Exception {
        UUID titular = UUID.randomUUID();
        UUID propostaId = criarProposta(titular, PROPOSTA_APROVAVEL);
        avaliar(propostaId);
        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isOk());
        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEITA"));
    }

    @Test
    void propostaRecusadaMostraMotivosENaoPodeSerAceita() throws Exception {
        UUID titular = UUID.randomUUID();
        UUID propostaId = criarProposta(titular, PROPOSTA_RECUSAVEL);
        avaliar(propostaId);

        mvc.perform(get("/cliente/propostas/" + propostaId).with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECUSADA"))
                .andExpect(jsonPath("$.ultimaAvaliacao.decisao").value("RECUSADA"))
                .andExpect(jsonPath("$.ultimaAvaliacao.razoes").isNotEmpty());

        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PROPOSTA_NAO_APROVADA"));
    }

    @Test
    void propostaAceitaNaoPodeSerReavaliadaPeloAnalista() throws Exception {
        UUID titular = UUID.randomUUID();
        UUID propostaId = criarProposta(titular, PROPOSTA_APROVAVEL);
        avaliar(propostaId);
        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite").with(cliente(titular)))
                .andExpect(status().isOk());

        mvc.perform(post("/propostas/" + propostaId + "/avaliacoes").with(analista())
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PROPOSTA_JA_ACEITA"));
        mvc.perform(get("/cliente/propostas/" + propostaId).with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEITA"));
    }

    @Test
    void clienteNaoAcessaConsoleOperacionalEAnalistaNaoAcessaAreaDoCliente() throws Exception {
        UUID cliente = UUID.randomUUID();
        mvc.perform(get("/propostas/" + UUID.randomUUID()).with(cliente(cliente)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/cliente/propostas").with(analista()))
                .andExpect(status().isForbidden());
    }

    @Test
    void idadeMenorDeDezoitoEhRejeitadaSemCriarProposta() throws Exception {
        UUID titular = UUID.randomUUID();
        String corpo = "{\"nome\":\"Cliente Menor\",\"cpf\":\"00000000000\",\"idade\":17,"
                + "\"rendaMensal\":3000.00,\"valorSolicitado\":6000.00,\"parcelas\":12,"
                + "\"politica\":\"CONSIGNADO_CLT\"}";

        mvc.perform(post("/cliente/propostas").with(cliente(titular))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"))
                .andExpect(jsonPath("$.detalhes[0]",
                        org.hamcrest.Matchers.containsString("18")));

        mvc.perform(get("/cliente/propostas").with(cliente(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void clienteEscolheAModalidadeEAPoliticaFicaRegistrada() throws Exception {
        UUID titular = UUID.randomUUID();
        String corpo = "{\"nome\":\"Cliente Consignado\",\"cpf\":\"00000000000\",\"idade\":30,"
                + "\"rendaMensal\":4000.00,\"valorSolicitado\":12000.00,\"parcelas\":12,"
                + "\"politica\":\"CONSIGNADO_CLT\"}";

        String json = mvc.perform(post("/cliente/propostas").with(cliente(titular))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politica").value("CONSIGNADO_CLT"))
                .andReturn().getResponse().getContentAsString();
        String propostaId = mapper.readTree(json).path("id").asText();

        mvc.perform(post("/propostas/" + propostaId + "/avaliacoes").with(analista())
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decisao").value("APROVADA"))
                .andExpect(jsonPath("$.politica").value("CONSIGNADO_CLT"))
                .andExpect(jsonPath("$.razoes[2]",
                        org.hamcrest.Matchers.containsString("Portaria MTE")));
    }

    @Test
    void jornadaCompletaComTokensReaisDeRegistroELogin() throws Exception {
        String email = "jornada-" + UUID.randomUUID() + "@example.test";
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente Jornada\",\"email\":\"" + email
                                + "\",\"senha\":\"SenhaSegura123\"}"))
                .andExpect(status().isCreated());
        String clienteToken = tokenDe(email, "SenhaSegura123");
        String analistaToken = tokenDe("analista@motor.local", "Analista123!");

        String corpo = mvc.perform(post("/cliente/propostas")
                        .header("Authorization", "Bearer " + clienteToken)
                        .contentType(MediaType.APPLICATION_JSON).content(PROPOSTA_APROVAVEL))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CADASTRADA"))
                .andReturn().getResponse().getContentAsString();
        String propostaId = mapper.readTree(corpo).path("id").asText();

        mvc.perform(post("/propostas/" + propostaId + "/avaliacoes")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + analistaToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decisao").value("APROVADA"));

        mvc.perform(post("/cliente/propostas/" + propostaId + "/aceite")
                        .header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEITA"));

        mvc.perform(get("/cliente/propostas/" + propostaId)
                        .header("Authorization", "Bearer " + analistaToken))
                .andExpect(status().isForbidden());
    }

    private String tokenDe(String email, String senha) throws Exception {
        String json = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = mapper.readTree(json);
        return node.path("accessToken").asText();
    }
}
