package com.fintech.credito.cliente.service;

import com.fintech.credito.cliente.dto.ClientePropostaRequest;
import com.fintech.credito.cliente.dto.ClientePropostaResponse;
import com.fintech.credito.cliente.exception.ClientePropostaNaoEncontradaException;
import com.fintech.credito.cliente.exception.PropostaNaoAprovadaException;
import com.fintech.credito.dto.AvaliacaoResponse;
import com.fintech.credito.model.Proposta;
import com.fintech.credito.model.StatusProposta;
import com.fintech.credito.repository.AvaliacaoRepository;
import com.fintech.credito.repository.PropostaRepository;
import com.fintech.credito.service.PropostaService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientePropostaService {
    private final PropostaRepository propostas;
    private final AvaliacaoRepository avaliacoes;
    private final PropostaService propostaService;
    public ClientePropostaService(PropostaRepository propostas, AvaliacaoRepository avaliacoes,
            PropostaService propostaService) {
        this.propostas = propostas; this.avaliacoes = avaliacoes; this.propostaService = propostaService;
    }
    @Transactional
    public ClientePropostaResponse cadastrar(ClientePropostaRequest request, UUID clienteId) {
        return resposta(propostaService.cadastrar(request, clienteId));
    }
    @Transactional(readOnly = true)
    public List<ClientePropostaResponse> listar(UUID clienteId) {
        return propostas.findAllByClienteIdOrderByCriadaEmDesc(clienteId).stream().map(this::resposta).toList();
    }
    @Transactional(readOnly = true)
    public ClientePropostaResponse consultar(UUID id, UUID clienteId) {
        return resposta(propostas.findByIdAndClienteId(id, clienteId)
                .orElseThrow(() -> new ClientePropostaNaoEncontradaException(id)));
    }
    @Transactional
    public ClientePropostaResponse aceitar(UUID id, UUID clienteId) {
        Proposta proposta = propostas.findByIdAndClienteId(id, clienteId)
                .orElseThrow(() -> new ClientePropostaNaoEncontradaException(id));
        if (proposta.getStatus() == StatusProposta.CADASTRADA || proposta.getStatus() == StatusProposta.RECUSADA) {
            throw new PropostaNaoAprovadaException();
        }
        proposta.registrarAceite();
        return resposta(propostas.save(proposta));
    }
    private ClientePropostaResponse resposta(Proposta proposta) {
        AvaliacaoResponse avaliacao = proposta.getUltimaAvaliacaoId() == null ? null
                : avaliacoes.findById(proposta.getUltimaAvaliacaoId()).map(AvaliacaoResponse::from).orElse(null);
        return ClientePropostaResponse.from(proposta, avaliacao);
    }
}
