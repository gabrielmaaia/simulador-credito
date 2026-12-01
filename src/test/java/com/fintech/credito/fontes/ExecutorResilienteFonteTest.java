package com.fintech.credito.fontes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ExecutorResilienteFonteTest {
    @Test
    void retryRecuperaFalhaTransitoriaEFechaOCircuito() {
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            ExecutorResilienteFonte resiliencia = new ExecutorResilienteFonte(executor, 3, 500, 0);
            CircuitBreakerFonte circuito = new CircuitBreakerFonte(2, 1000);
            AtomicInteger chamadas = new AtomicInteger();

            ConsultaFonte<String> resultado = resiliencia.executar("TESTE", () -> {
                if (chamadas.getAndIncrement() == 0) {
                    throw new IllegalStateException("Falha transitória de teste");
                }
                return "ok";
            }, circuito);

            assertEquals("ok", resultado.dados());
            assertEquals(2, resultado.tentativas());
            assertTrue(resultado.recuperadaAposRetry());
            assertEquals(CircuitBreakerFonte.Estado.FECHADO, circuito.estado());
        }
    }

    @Test
    void timeoutCancelaTentativasEAbertaOCircuito() {
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            ExecutorResilienteFonte resiliencia = new ExecutorResilienteFonte(executor, 2, 30, 0);
            CircuitBreakerFonte circuito = new CircuitBreakerFonte(2, 1000);
            AtomicInteger chamadas = new AtomicInteger();

            FonteIndisponivelException erro = assertThrows(FonteIndisponivelException.class,
                    () -> resiliencia.executar("LENTA", () -> {
                        chamadas.incrementAndGet();
                        Thread.sleep(5000);
                        return "atrasado";
                    }, circuito));

            assertEquals("LENTA", erro.getFonte());
            assertEquals(2, erro.getTentativas());
            assertEquals(CircuitBreakerFonte.Estado.ABERTO, circuito.estado());
            assertEquals(2, chamadas.get());
            assertThrows(FonteIndisponivelException.class,
                    () -> resiliencia.executar("LENTA", () -> "não deve chamar", circuito));
        }
    }

    @Test
    void circuitoEmMeiaAberturaPermiteUmaSondaEAFechaComSucesso() throws Exception {
        CircuitBreakerFonte circuito = new CircuitBreakerFonte(1, 20);
        assertTrue(circuito.permitirChamada());
        circuito.registrarFalha();
        assertEquals(CircuitBreakerFonte.Estado.ABERTO, circuito.estado());

        TimeUnit.MILLISECONDS.sleep(30);
        assertTrue(circuito.permitirChamada());
        assertEquals(CircuitBreakerFonte.Estado.MEIA_ABERTURA, circuito.estado());
        assertFalse(circuito.permitirChamada());
        circuito.registrarSucesso();
        assertEquals(CircuitBreakerFonte.Estado.FECHADO, circuito.estado());
        assertEquals(0, circuito.falhasConsecutivas());
    }
}
