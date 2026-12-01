package com.fintech.credito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ANALISTA")
class AvaliacaoLimiteMonetarioTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;

    @Test
    void devePersistirRecusaMesmoComComprometimentoAltoDentroDoContrato() throws Exception {
        String json = """
                {"nome":"Pessoa Sintetica Limite","cpf":"00000000000","idade":30,
                 "rendaMensal":0.01,"valorSolicitado":999999999999.99,
                 "parcelas":1,"politica":"CONSERVADORA"}
                """;
        var cadastro = mvc.perform(post("/propostas").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn();
        String propostaId = mapper.readTree(cadastro.getResponse().getContentAsByteArray()).path("id").asText();
        var resposta = mvc.perform(post("/propostas/{id}/avaliacoes", propostaId)
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isCreated()).andReturn();
        var avaliacao = mapper.readTree(resposta.getResponse().getContentAsByteArray());
        assertEquals("RECUSADA", avaliacao.path("decisao").asText());
        assertEquals(0, avaliacao.path("comprometimentoRenda").decimalValue()
                .compareTo(new BigDecimal("99999999999999")));
        var consulta = mvc.perform(get("/avaliacoes/{id}", avaliacao.path("id").asText()))
                .andExpect(status().isOk()).andReturn();
        assertEquals(avaliacao, mapper.readTree(consulta.getResponse().getContentAsByteArray()));
    }
}
