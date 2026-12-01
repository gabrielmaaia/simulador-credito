package com.fintech.credito.fontes;

import com.fintech.credito.model.Proposta;

public interface FonteRenda {
    DadosRenda consultar(Proposta proposta);
}
