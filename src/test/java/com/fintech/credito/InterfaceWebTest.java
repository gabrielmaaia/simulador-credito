package com.fintech.credito;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class InterfaceWebTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void raizDeveEncaminharParaPaginaInicial() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
    }

    @Test
    void paginaDeveConterFormularioConsultaEAssetsLocais() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("lang=\"pt-BR\"")))
                .andExpect(content().string(containsString("id=\"proposta-form\"")))
                .andExpect(content().string(containsString("id=\"consulta-form\"")))
                .andExpect(content().string(containsString("name=\"idade\"")))
                .andExpect(content().string(containsString("/styles.css")))
                .andExpect(content().string(containsString("/app.js")));
    }

    @Test
    void paginaDevePermitirAvaliacaoEExibirDecisaoEMotivos() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CADASTRADA não significa APROVADA")))
                .andExpect(content().string(containsString("Consignado CLT · 35%")))
                .andExpect(content().string(containsString("Portaria MTE nº 435/2025")))
                .andExpect(content().string(containsString("Lei nº 14.509/2022")))
                .andExpect(content().string(containsString("Didática Conservadora · 30%")))
                .andExpect(content().string(containsString("Didática Flexível · 40%")))
                .andExpect(content().string(containsString("Mínimo 18 anos completos")))
                .andExpect(content().string(containsString("id=\"avaliar-button\"")))
                .andExpect(content().string(containsString("id=\"avaliacao-razoes\"")))
                .andExpect(content().string(containsString("Fontes simuladas e resiliência")))
                .andExpect(content().string(containsString("Idempotency-Key")))
                .andExpect(content().string(containsString("Consultar avaliação salva")));
    }

    @Test
    void javascriptDeveReutilizarAChaveIdempotenteEExibirAsFontes() throws Exception {
        mvc.perform(get("/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("'Idempotency-Key': chave")))
                .andExpect(content().string(containsString("evaluationKeyFor")))
                .andExpect(content().string(containsString("fontes.tempoParaleloMs")))
                .andExpect(content().string(containsString("result.status === 503")));
    }

    @Test
    void cssDeveSerServidoLocalmente() throws Exception {
        mvc.perform(get("/styles.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/css"))
                .andExpect(content().string(containsString(".workspace")));
    }

    @Test
    void javascriptDeveUsarOsEndpointsReaisSemHtmlExecutavel() throws Exception {
        mvc.perform(get("/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("fetch(path")))
                .andExpect(content().string(containsString("apiRequest('/propostas'")))
                .andExpect(content().string(containsString("encodeURIComponent(id)")))
                .andExpect(content().string(containsString("/avaliacoes")))
                .andExpect(content().string(containsString("renderEvaluation")))
                .andExpect(content().string(not(containsString("innerHTML"))));
    }

    @Test
    void iconeDeveSerServidoSemDependenciaExterna() throws Exception {
        mvc.perform(get("/favicon.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"));
    }
}
