package br.com.alertas.comum;

import java.time.Duration;

public class MuitasTentativasException extends RuntimeException {

    private final Duration espera;

    public MuitasTentativasException(Duration espera) {
        super("Muitas tentativas. Espere alguns minutos e tente de novo.");
        this.espera = espera;
    }

    public Duration getEspera() {
        return espera;
    }
}
