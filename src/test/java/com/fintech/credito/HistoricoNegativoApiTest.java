package com.fintech.credito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.credito.repository.PropostaRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A ocorrência negativa é uma configuração local do histórico sintético. Ela precisa recusar a
 * proposta citando a regra didática, sem se apresentar como score de mercado.
 */
@SpringBootTest(properties = {
        "app.fontes.simuladas.historico.ocorrencias-negativas=1",
        "app.fontes.simuladas.historico.atraso-ms=0",
        "app.fontes.simuladas.renda.atraso-ms=0"
})
@AutoConfigureMockMvc
@WithMockUser(roles = "ANALISTA")
class HistoricoNegativoApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PropostaRepository propostaRepository;

    @Test
    void ocorrenciaNegativaNoHistoricoSinteticoRecusaComMotivoDidatico() throws Exception {
        var proposta = objectMapper.createObjectNode();
        proposta.put("nome", "Pessoa Sintética");
        proposta.put("cpf", "00000000000");
        proposta.put("idade", 30);
        proposta.put("rendaMensal", new BigDecimal("5000.00"));
        proposta.put("valorSolicitado", new BigDecimal("12000.00"));
        proposta.put("parcelas", 12);
        proposta.put("politica", "CONSERVADORA");

        String cadastro = mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID propostaId = UUID.fromString(objectMapper.readTree(cadastro).path("id").asText());

        String avaliacao = mockMvc.perform(post("/propostas/{id}/avaliacoes", propostaId)
                        .header("Idempotency-Key", "historico-" + UUID.randomUUID())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decisao").value("RECUSADA"))
                .andExpect(jsonPath("$.fontes.ocorrenciasNegativasHistorico").value(1))
                .andExpect(jsonPath("$.fontes.fonteHistorico").value("HISTORICO_SIMULADO"))
                .andReturn().getResponse().getContentAsString();

        JsonNode corpo = objectMapper.readTree(avaliacao);
        String razoes = corpo.path("razoes").toString();
        assertTrue(razoes.contains("Regra didática configurada no projeto"),
                "A recusa deve citar a regra didática: " + razoes);
        assertTrue(razoes.contains("não é score nem regra universal"),
                "A recusa não pode ser apresentada como score de mercado: " + razoes);
        assertTrue(razoes.contains("Fonte de renda RENDA_SIMULADA"), razoes);
        assertEquals("RECUSADA", propostaRepository.findById(propostaId).orElseThrow().getStatus().name());

        mockMvc.perform(get("/cliente/propostas/{id}", propostaId))
                .andExpect(status().isForbidden());
    }
}
