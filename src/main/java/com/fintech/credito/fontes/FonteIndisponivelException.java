package com.fintech.credito.fontes;

public class FonteIndisponivelException extends RuntimeException {
    private final String fonte;
    private final int tentativas;
    private final String circuito;

    public FonteIndisponivelException(String fonte, int tentativas, String circuito, Throwable cause) {
        super("A fonte " + fonte + " está indisponível após " + tentativas + " tentativa(s).", cause);
        this.fonte = fonte;
        this.tentativas = tentativas;
        this.circuito = circuito;
    }

    public String getFonte() {
        return fonte;
    }

    public int getTentativas() {
        return tentativas;
    }

    public String getCircuito() {
        return circuito;
    }
}
