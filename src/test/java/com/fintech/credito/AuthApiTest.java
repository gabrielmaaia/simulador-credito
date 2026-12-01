package com.fintech.credito;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void registraClienteComEmailNormalizadoSemDevolverSenha() throws Exception {
        String email = "cliente-" + UUID.randomUUID() + "@example.test";
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente Teste\",\"email\":\"  " + email.toUpperCase()
                                + "  \",\"senha\":\"SenhaSegura123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.nome").value("Cliente Teste"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.papel").value("CLIENTE"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void rejeitaEmailDuplicadoCom409() throws Exception {
        String email = "duplicado-" + UUID.randomUUID() + "@example.test";
        String body = "{\"nome\":\"Cliente\",\"email\":\"" + email + "\",\"senha\":\"SenhaSegura123\"}";
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("E-mail já cadastrado."));
    }

    @Test
    void loginEmiteBearerComClaimsEPermiteApenasPapelCorrespondente() throws Exception {
        String email = "login-" + UUID.randomUUID() + "@example.test";
        String registro = "{\"nome\":\"Cliente Login\",\"email\":\"" + email + "\",\"senha\":\"SenhaSegura123\"}";
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON).content(registro))
                .andExpect(status().isCreated());
        MvcResult login = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"senha\":\"SenhaSegura123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(7200))
                .andExpect(jsonPath("$.papel").value("CLIENTE"))
                .andReturn();
        String token = mapper.readTree(login.getResponse().getContentAsByteArray()).path("accessToken").asText();
        mvc.perform(get("/propostas/" + UUID.randomUUID()).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void credencialInvalidaTemRespostaUniforme401() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inexistente@example.test\",\"senha\":\"SenhaSegura123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("E-mail ou senha inválidos."));
    }

    @Test
    void rotaProtegidaSemTokenRetorna401() throws Exception {
        mvc.perform(get("/propostas/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }
}
