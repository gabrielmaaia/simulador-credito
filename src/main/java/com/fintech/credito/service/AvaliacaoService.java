package com.fintech.credito.service;

import com.fintech.credito.domain.PoliticaCredito;
import com.fintech.credito.domain.ResultadoPolitica;
import com.fintech.credito.dto.AvaliacaoResponse;
import com.fintech.credito.exception.AvaliacaoNaoEncontradaException;
import com.fintech.credito.exception.ChaveIdempotenciaConflitanteException;
import com.fintech.credito.exception.ChaveIdempotenciaInvalidaException;
import com.fintech.credito.exception.PropostaJaAceitaException;
import com.fintech.credito.exception.PropostaNaoEncontradaException;
import com.fintech.credito.fontes.DadosFontesAvaliacao;
import com.fintech.credito.fontes.DadosHistorico;
import com.fintech.credito.fontes.DadosRenda;
import com.fintech.credito.fontes.OrquestradorFontes;
import com.fintech.credito.model.Avaliacao;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.StatusProposta;
import com.fintech.credito.model.TipoPolitica;
import com.fintech.credito.repository.AvaliacaoRepository;
import com.fintech.credito.repository.PropostaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AvaliacaoService {
    private static final int QUANTIDADE_TRAVAS = 64;

    private final PropostaRepository propostaRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final OrquestradorFontes orquestradorFontes;
    private final Map<TipoPolitica, PoliticaCredito> politicasPorTipo;
    private final ReentrantLock[] travasChave = criarTravas();

    public AvaliacaoService(
            PropostaRepository propostaRepository,
            AvaliacaoRepository avaliacaoRepository,
            OrquestradorFontes orquestradorFontes,
            List<PoliticaCredito> politicas) {
        this.propostaRepository = propostaRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.orquestradorFontes = orquestradorFontes;
        this.politicasPorTipo = politicas.stream()
                .collect(Collectors.toUnmodifiableMap(PoliticaCredito::tipo, Function.identity()));
    }

    @Transactional
    public AvaliacaoResponse avaliar(UUID propostaId, String chaveIdempotencia) {
        validarChaveIdempotencia(chaveIdempotencia);
        ReentrantLock trava = travasChave[Math.floorMod(chaveIdempotencia.hashCode(), travasChave.length)];
        trava.lock();
        try {
            return avaliarComChave(propostaId, chaveIdempotencia);
        } finally {
            trava.unlock();
        }
    }

    private AvaliacaoResponse avaliarComChave(UUID propostaId, String chaveIdempotencia) {
        var repetida = avaliacaoRepository.findByChaveIdempotencia(chaveIdempotencia);
        if (repetida.isPresent()) {
            Avaliacao anterior = repetida.get();
            if (!anterior.getPropostaId().equals(propostaId)) {
                throw new ChaveIdempotenciaConflitanteException(chaveIdempotencia);
            }
            return AvaliacaoResponse.from(anterior);
        }

        Proposta proposta = propostaRepository.findById(propostaId)
                .orElseThrow(() -> new PropostaNaoEncontradaException(propostaId));
        if (proposta.getStatus() == StatusProposta.ACEITA) {
            throw new PropostaJaAceitaException(propostaId);
        }
        PoliticaCredito politica = politicasPorTipo.get(proposta.getPolitica());
        if (politica == null) {
            throw new IllegalStateException("Política não configurada: " + proposta.getPolitica());
        }

        long inicio = System.nanoTime();
        DadosFontesAvaliacao fontes = orquestradorFontes.consultarEmParalelo(proposta);
        DadosRenda renda = fontes.renda().dados();
        DadosHistorico historico = fontes.historico().dados();

        ResultadoPolitica resultado = politica.avaliar(
                renda.rendaMensal(), proposta.getValorSolicitado(), proposta.getParcelas());
        resultado = resultado.comRazao("Fonte de renda " + renda.fonte() + ": " + renda.descricao()
                + "; renda considerada R$ " + renda.rendaMensal().toPlainString() + ". Tentativas: "
                + fontes.renda().tentativas() + "; tempo: " + fontes.renda().duracaoMs() + " ms.");
        resultado = resultado.comRazao("Fonte de histórico " + historico.fonte() + ": "
                + historico.descricao() + ". Tentativas: " + fontes.historico().tentativas()
                + "; tempo: " + fontes.historico().duracaoMs() + " ms.");
        resultado = resultado.comRazao("Renda e histórico consultados em paralelo; tempo total das fontes: "
                + fontes.tempoParaleloMs() + " ms.");
        if (historico.ocorrenciasNegativas() > 0) {
            resultado = resultado.recusarComRazao("Regra didática configurada no projeto: ocorrência(s) negativa(s) "
                    + "no histórico sintético impede(m) aprovação. Isso não é score nem regra universal de mercado.");
        }

        long tempoProcessamentoMs = Math.max(0L,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio));
        Avaliacao avaliacao = avaliacaoRepository.save(new Avaliacao(
                proposta.getId(), chaveIdempotencia, resultado, fontes, Instant.now(), tempoProcessamentoMs));
        proposta.registrarAvaliacao(avaliacao.getId(), resultado.decisao());
        propostaRepository.save(proposta);
        return AvaliacaoResponse.from(avaliacao);
    }

    private static void validarChaveIdempotencia(String chave) {
        if (chave == null || !chave.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ChaveIdempotenciaInvalidaException();
        }
    }

    private static ReentrantLock[] criarTravas() {
        ReentrantLock[] travas = new ReentrantLock[QUANTIDADE_TRAVAS];
        for (int i = 0; i < travas.length; i++) {
            travas[i] = new ReentrantLock();
        }
        return travas;
    }

    @Transactional(readOnly = true)
    public AvaliacaoResponse consultar(UUID id) {
        Avaliacao avaliacao = avaliacaoRepository.findById(id)
                .orElseThrow(() -> new AvaliacaoNaoEncontradaException(id));
        return AvaliacaoResponse.from(avaliacao);
    }
}
