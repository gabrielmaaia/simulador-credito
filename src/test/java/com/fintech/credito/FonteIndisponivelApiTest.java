package com.fintech.credito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.credito.repository.AvaliacaoRepository;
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
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.fontes.simuladas.renda.falhas-iniciais=100",
        "app.resiliencia.max-tentativas=1",
        "app.resiliencia.limite-falhas=1",
        "app.resiliencia.espera-retry-ms=0"
})
@AutoConfigureMockMvc
@WithMockUser(roles = "ANALISTA")
class FonteIndisponivelApiTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AvaliacaoRepository avaliacaoRepository;
    @Autowired private PropostaRepository propostaRepository;

    @Test
    void indisponibilidadeRetorna503SemCriarAvaliacaoNemAtualizarProposta() throws Exception {
        var proposta = objectMapper.createObjectNode();
        proposta.put("nome", "Pessoa Sintética");
        proposta.put("cpf", "00000000000");
        proposta.put("idade", 30);
        proposta.put("rendaMensal", new BigDecimal("3000.00"));
        proposta.put("valorSolicitado", new BigDecimal("500.00"));
        proposta.put("parcelas", 5);
        proposta.put("politica", "CONSERVADORA");
        MvcResult criada = mockMvc.perform(post("/propostas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(proposta)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode cadastro = objectMapper.readTree(criada.getResponse().getContentAsString());
        UUID propostaId = UUID.fromString(cadastro.path("id").asText());
        long avaliacoesAntes = avaliacaoRepository.count();

        mockMvc.perform(post("/propostas/{id}/avaliacoes", propostaId)
                        .header("Idempotency-Key", "falha-" + UUID.randomUUID())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("FONTE_INDISPONIVEL"))
                .andExpect(jsonPath("$.detalhes[0]").value(org.hamcrest.Matchers.containsString("circuito=ABERTO")));

        assertEquals(avaliacoesAntes, avaliacaoRepository.count());
        assertEquals("CADASTRADA", propostaRepository.findById(propostaId).orElseThrow().getStatus().name());
    }
}
