package com.fintech.credito.service;

import com.fintech.credito.dto.AvaliacaoResponse;
import com.fintech.credito.dto.PropostaRequest;
import com.fintech.credito.dto.PropostaResponse;
import com.fintech.credito.exception.AvaliacaoNaoEncontradaException;
import com.fintech.credito.exception.PropostaNaoEncontradaException;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.repository.AvaliacaoRepository;
import com.fintech.credito.repository.PropostaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PropostaService {

    private final PropostaRepository propostaRepository;
    private final AvaliacaoRepository avaliacaoRepository;

    public PropostaService(
            PropostaRepository propostaRepository,
            AvaliacaoRepository avaliacaoRepository) {
        this.propostaRepository = propostaRepository;
        this.avaliacaoRepository = avaliacaoRepository;
    }

    @Transactional
    public PropostaResponse cadastrar(PropostaRequest entrada) {
        return PropostaResponse.from(propostaRepository.save(new Proposta(entrada)));
    }

    @Transactional
    public Proposta cadastrar(com.fintech.credito.cliente.dto.ClientePropostaRequest entrada, UUID clienteId) {
        // A modalidade vem do formulário do cliente; o servidor não escolhe política por conta própria.
        PropostaRequest legado = new PropostaRequest(entrada.nome(), entrada.cpf(), entrada.idade(),
                entrada.rendaMensal(), entrada.valorSolicitado(), entrada.parcelas(), entrada.politica());
        return propostaRepository.save(new Proposta(legado, clienteId));
    }

    @Transactional(readOnly = true)
    public PropostaResponse consultar(UUID id) {
        Proposta proposta = propostaRepository.findById(id)
                .orElseThrow(() -> new PropostaNaoEncontradaException(id));
        UUID ultimaAvaliacaoId = proposta.getUltimaAvaliacaoId();
        AvaliacaoResponse ultimaAvaliacao = ultimaAvaliacaoId == null
                ? null
                : avaliacaoRepository.findById(ultimaAvaliacaoId)
                        .map(AvaliacaoResponse::from)
                        .orElseThrow(() -> new AvaliacaoNaoEncontradaException(ultimaAvaliacaoId));
        return PropostaResponse.from(proposta, ultimaAvaliacao);
    }
}
