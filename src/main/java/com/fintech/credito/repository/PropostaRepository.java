package com.fintech.credito.repository;

import com.fintech.credito.model.Proposta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PropostaRepository extends JpaRepository<Proposta, UUID> {
    List<Proposta> findAllByClienteIdOrderByCriadaEmDesc(UUID clienteId);
    Optional<Proposta> findByIdAndClienteId(UUID id, UUID clienteId);
}
