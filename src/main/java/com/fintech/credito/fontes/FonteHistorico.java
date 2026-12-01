package com.fintech.credito.fontes;

import com.fintech.credito.model.Proposta;

public interface FonteHistorico {
    DadosHistorico consultar(Proposta proposta);
}
