package com.fintech.credito.model;

import com.fintech.credito.dto.PropostaRequest;
import com.fintech.credito.domain.StatusDecisao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "propostas")
public class Proposta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 11)
    private String cpf;

    @Column(nullable = false)
    private Integer idade;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal rendaMensal;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valorSolicitado;

    @Column(nullable = false)
    private Integer parcelas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoPolitica politica;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusProposta status;

    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(nullable = true)
    private UUID ultimaAvaliacaoId;

    @Column(nullable = true)
    private UUID clienteId;

    protected Proposta() {
    }

    public Proposta(PropostaRequest entrada) {
        nome = entrada.nome().trim();
        cpf = entrada.cpf();
        idade = entrada.idade();
        rendaMensal = entrada.rendaMensal();
        valorSolicitado = entrada.valorSolicitado();
        parcelas = entrada.parcelas();
        politica = entrada.politica();
        status = StatusProposta.CADASTRADA;
        criadaEm = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Proposta(PropostaRequest entrada, UUID clienteId) {
        this(entrada);
        this.clienteId = Objects.requireNonNull(clienteId, "clienteId não pode ser nulo");
    }

    public void registrarAvaliacao(UUID avaliacaoId, StatusDecisao decisao) {
        ultimaAvaliacaoId = Objects.requireNonNull(avaliacaoId, "avaliacaoId não pode ser nulo");
        status = switch (Objects.requireNonNull(decisao, "decisao não pode ser nula")) {
            case APROVADA -> StatusProposta.APROVADA;
            case RECUSADA -> StatusProposta.RECUSADA;
        };
    }

    public boolean pertenceAo(UUID titularId) {
        return titularId != null && titularId.equals(clienteId);
    }

    public void registrarAceite() {
        if (status == StatusProposta.APROVADA) {
            status = StatusProposta.ACEITA;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCpf() {
        return cpf;
    }

    public Integer getIdade() {
        return idade;
    }

    public BigDecimal getRendaMensal() {
        return rendaMensal;
    }

    public BigDecimal getValorSolicitado() {
        return valorSolicitado;
    }

    public Integer getParcelas() {
        return parcelas;
    }

    public TipoPolitica getPolitica() {
        return politica;
    }

    public StatusProposta getStatus() {
        return status;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public UUID getUltimaAvaliacaoId() {
        return ultimaAvaliacaoId;
    }

    public UUID getClienteId() {
        return clienteId;
    }
}
