package com.fintech.credito.repository;

import com.fintech.credito.model.Avaliacao;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, UUID> {
    Optional<Avaliacao> findByChaveIdempotencia(String chaveIdempotencia);
}
