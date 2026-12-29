package br.com.alertas.ocorrencia;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StatusOcorrenciaTest {

    @Test
    void segueOFluxoNormal() {
        assertTrue(StatusOcorrencia.ABERTA.podeIrPara(StatusOcorrencia.EM_ANALISE));
        assertTrue(StatusOcorrencia.EM_ANALISE.podeIrPara(StatusOcorrencia.RESOLVIDA));
    }

    @Test
    void naoPulaAAnalise() {
        assertFalse(StatusOcorrencia.ABERTA.podeIrPara(StatusOcorrencia.RESOLVIDA));
    }

    @Test
    void estadosFinaisNaoMudam() {
        for (StatusOcorrencia destino : StatusOcorrencia.values()) {
            assertFalse(StatusOcorrencia.RESOLVIDA.podeIrPara(destino));
            assertFalse(StatusOcorrencia.DESCARTADA.podeIrPara(destino));
        }
    }
}
