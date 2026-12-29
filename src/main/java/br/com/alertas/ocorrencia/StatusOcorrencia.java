package br.com.alertas.ocorrencia;

import java.util.Set;

/** Máquina de estados: ABERTA -> EM_ANALISE -> RESOLVIDA, com DESCARTADA como saída alternativa. */
public enum StatusOcorrencia {
    ABERTA, EM_ANALISE, RESOLVIDA, DESCARTADA;

    private Set<StatusOcorrencia> proximos() {
        return switch (this) {
            case ABERTA -> Set.of(EM_ANALISE, DESCARTADA);
            case EM_ANALISE -> Set.of(RESOLVIDA, DESCARTADA);
            case RESOLVIDA, DESCARTADA -> Set.of();
        };
    }

    public boolean podeIrPara(StatusOcorrencia novo) {
        return proximos().contains(novo);
    }
}
