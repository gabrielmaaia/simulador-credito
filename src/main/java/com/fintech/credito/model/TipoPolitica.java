package com.fintech.credito.model;

/**
 * Perfis de avaliação disponíveis.
 *
 * <p>CONSERVADORA (30%) e FLEXIVEL (40%) são cenários didáticos criados para o projeto;
 * não são percentuais oficiais de crédito pessoal. CONSIGNADO_CLT e
 * CONSIGNADO_SERVIDOR_FEDERAL são referências de margem delimitadas à modalidade
 * consignada e não valem para crédito pessoal livre.</p>
 */
public enum TipoPolitica {
    CONSERVADORA,
    FLEXIVEL,
    CONSIGNADO_CLT,
    CONSIGNADO_SERVIDOR_FEDERAL
}
