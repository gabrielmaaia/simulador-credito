package com.fintech.credito.model;

import com.fintech.credito.domain.ResultadoPolitica;
import com.fintech.credito.domain.StatusDecisao;
import com.fintech.credito.fontes.DadosFontesAvaliacao;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "avaliacoes")
public class Avaliacao {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID propostaId;

    @Column(nullable = false, unique = true, length = 128)
    private String chaveIdempotencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoPolitica politica;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusDecisao decisao;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal parcelaEstimada;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal comprometimentoRenda;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal limiteComprometimento;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "avaliacao_razoes",
            joinColumns = @JoinColumn(name = "avaliacao_id", nullable = false))
    @OrderColumn(name = "ordem")
    @Column(name = "texto", nullable = false, length = 512)
    private List<String> razoes = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant avaliadaEm;

    @PositiveOrZero
    @Column(nullable = false)
    private long tempoProcessamentoMs;

    @Column(nullable = false, length = 64)
    private String fonteRenda;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal rendaConsiderada;

    @PositiveOrZero
    @Column(nullable = false)
    private int tentativasRenda;

    @PositiveOrZero
    @Column(nullable = false)
    private long tempoRendaMs;

    @Column(nullable = false, length = 64)
    private String fonteHistorico;

    @PositiveOrZero
    @Column(nullable = false)
    private int ocorrenciasNegativasHistorico;

    @PositiveOrZero
    @Column(nullable = false)
    private int tentativasHistorico;

    @PositiveOrZero
    @Column(nullable = false)
    private long tempoHistoricoMs;

    @PositiveOrZero
    @Column(nullable = false)
    private long tempoFontesMs;

    protected Avaliacao() {
    }

    public Avaliacao(
            UUID propostaId,
            String chaveIdempotencia,
            ResultadoPolitica resultado,
            DadosFontesAvaliacao fontes,
            Instant avaliadaEm,
            long tempoProcessamentoMs) {
        if (tempoProcessamentoMs < 0) {
            throw new IllegalArgumentException("tempoProcessamentoMs não pode ser negativo");
        }
        this.propostaId = Objects.requireNonNull(propostaId, "propostaId não pode ser nulo");
        this.chaveIdempotencia = Objects.requireNonNull(
                chaveIdempotencia, "chaveIdempotencia não pode ser nula");
        this.politica = Objects.requireNonNull(resultado, "resultado não pode ser nulo").politica();
        this.decisao = resultado.decisao();
        this.parcelaEstimada = resultado.parcelaEstimada();
        this.comprometimentoRenda = resultado.comprometimentoRenda();
        this.limiteComprometimento = resultado.limiteComprometimento();
        this.razoes = new ArrayList<>(resultado.razoes());
        this.avaliadaEm = Objects.requireNonNull(avaliadaEm, "avaliadaEm não pode ser nulo")
                .truncatedTo(ChronoUnit.MICROS);
        this.tempoProcessamentoMs = tempoProcessamentoMs;
        DadosFontesAvaliacao dadosFontes = Objects.requireNonNull(fontes, "fontes não pode ser nulo");
        this.fonteRenda = dadosFontes.renda().dados().fonte();
        this.rendaConsiderada = dadosFontes.renda().dados().rendaMensal();
        this.tentativasRenda = dadosFontes.renda().tentativas();
        this.tempoRendaMs = dadosFontes.renda().duracaoMs();
        this.fonteHistorico = dadosFontes.historico().dados().fonte();
        this.ocorrenciasNegativasHistorico = dadosFontes.historico().dados().ocorrenciasNegativas();
        this.tentativasHistorico = dadosFontes.historico().tentativas();
        this.tempoHistoricoMs = dadosFontes.historico().duracaoMs();
        this.tempoFontesMs = dadosFontes.tempoParaleloMs();
    }

    public UUID getId() {
        return id;
    }

    public UUID getPropostaId() {
        return propostaId;
    }

    public TipoPolitica getPolitica() {
        return politica;
    }

    public StatusDecisao getDecisao() {
        return decisao;
    }

    public BigDecimal getParcelaEstimada() {
        return parcelaEstimada;
    }

    public BigDecimal getComprometimentoRenda() {
        return comprometimentoRenda;
    }

    public BigDecimal getLimiteComprometimento() {
        return limiteComprometimento;
    }

    public List<String> getRazoes() {
        return List.copyOf(razoes);
    }

    public Instant getAvaliadaEm() {
        return avaliadaEm;
    }

    public long getTempoProcessamentoMs() {
        return tempoProcessamentoMs;
    }

    public String getChaveIdempotencia() { return chaveIdempotencia; }
    public String getFonteRenda() { return fonteRenda; }
    public BigDecimal getRendaConsiderada() { return rendaConsiderada; }
    public int getTentativasRenda() { return tentativasRenda; }
    public long getTempoRendaMs() { return tempoRendaMs; }
    public String getFonteHistorico() { return fonteHistorico; }
    public int getOcorrenciasNegativasHistorico() { return ocorrenciasNegativasHistorico; }
    public int getTentativasHistorico() { return tentativasHistorico; }
    public long getTempoHistoricoMs() { return tempoHistoricoMs; }
    public long getTempoFontesMs() { return tempoFontesMs; }
}
