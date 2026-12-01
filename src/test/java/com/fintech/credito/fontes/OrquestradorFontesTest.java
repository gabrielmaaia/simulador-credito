package com.fintech.credito.fontes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fintech.credito.dto.PropostaRequest;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.TipoPolitica;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class OrquestradorFontesTest {
    @Test
    void consultaRendaEHistoricoEmParalelo() {
        try (ExecutorService coordenador = Executors.newFixedThreadPool(2);
             ExecutorService chamadas = Executors.newFixedThreadPool(4)) {
            CountDownLatch ambasIniciaram = new CountDownLatch(2);
            FonteRenda renda = proposta -> {
                ambasIniciaram.countDown();
                aguardarAmbas(ambasIniciaram);
                return new DadosRenda(proposta.getRendaMensal(), "RENDA_TESTE", "valor fictício");
            };
            FonteHistorico historico = proposta -> {
                ambasIniciaram.countDown();
                aguardarAmbas(ambasIniciaram);
                return new DadosHistorico(0, "HISTORICO_TESTE", "nenhuma pendência sintética");
            };
            ExecutorResilienteFonte resiliencia = new ExecutorResilienteFonte(chamadas, 1, 1000, 0);
            OrquestradorFontes orquestrador = new OrquestradorFontes(
                    renda, historico, resiliencia,
                    new CircuitBreakerFonte(2, 1000), new CircuitBreakerFonte(2, 1000),
                    coordenador, 1000);
            Proposta proposta = new Proposta(new PropostaRequest(
                    "Pessoa Teste", "00000000000", 30, new BigDecimal("3000.00"),
                    new BigDecimal("500.00"), 5, TipoPolitica.CONSERVADORA));

            DadosFontesAvaliacao resultado = orquestrador.consultarEmParalelo(proposta);

            assertEquals(0, ambasIniciaram.getCount());
            assertEquals("RENDA_TESTE", resultado.renda().dados().fonte());
            assertEquals("HISTORICO_TESTE", resultado.historico().dados().fonte());
            assertTrue(resultado.tempoParaleloMs() < 1000);
        }
    }

    private static void aguardarAmbas(CountDownLatch latch) {
        try {
            if (!latch.await(500, TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("A outra fonte não foi iniciada em paralelo.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
