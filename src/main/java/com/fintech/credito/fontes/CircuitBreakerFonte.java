package com.fintech.credito.fontes;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

public final class CircuitBreakerFonte {
    public enum Estado { FECHADO, ABERTO, MEIA_ABERTURA }

    private final int limiteFalhas;
    private final long tempoAberturaNanos;
    private Estado estado = Estado.FECHADO;
    private int falhasConsecutivas;
    private long abrirAteNanos;
    private boolean testeEmAndamento;

    public CircuitBreakerFonte(int limiteFalhas, long tempoAberturaMs) {
        if (limiteFalhas < 1) {
            throw new IllegalArgumentException("limiteFalhas deve ser positivo");
        }
        if (tempoAberturaMs < 1) {
            throw new IllegalArgumentException("tempoAberturaMs deve ser positivo");
        }
        this.limiteFalhas = limiteFalhas;
        this.tempoAberturaNanos = TimeUnit.MILLISECONDS.toNanos(tempoAberturaMs);
    }

    public synchronized boolean permitirChamada() {
        if (estado == Estado.ABERTO) {
            if (System.nanoTime() < abrirAteNanos) {
                return false;
            }
            estado = Estado.MEIA_ABERTURA;
            testeEmAndamento = false;
        }
        if (estado == Estado.MEIA_ABERTURA) {
            if (testeEmAndamento) {
                return false;
            }
            testeEmAndamento = true;
        }
        return true;
    }

    public synchronized void registrarSucesso() {
        estado = Estado.FECHADO;
        falhasConsecutivas = 0;
        testeEmAndamento = false;
        abrirAteNanos = 0;
    }

    public synchronized void registrarFalha() {
        if (estado == Estado.MEIA_ABERTURA || ++falhasConsecutivas >= limiteFalhas) {
            estado = Estado.ABERTO;
            abrirAteNanos = System.nanoTime() + tempoAberturaNanos;
            testeEmAndamento = false;
        }
    }

    public synchronized Estado estado() {
        return Objects.requireNonNull(estado);
    }

    public synchronized int falhasConsecutivas() {
        return falhasConsecutivas;
    }
}
