package br.com.alertas.sensor;

import io.awspring.cloud.sqs.annotation.SqsListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Se o método lançar erro, a mensagem não é apagada e volta para a fila depois do visibility timeout. */
@Component
@ConditionalOnProperty("app.worker.ativo")
class ConsumidorDeLeituras {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorDeLeituras.class);

    private final SensorService sensores;

    ConsumidorDeLeituras(SensorService sensores) {
        this.sensores = sensores;
    }

    @SqsListener(LeituraController.FILA)
    void leitura(LeituraRecebida leitura) {
        sensores.processar(leitura);
    }

    /** Quem agenda é o EventBridge Scheduler, a cada 15 minutos. O conteúdo da mensagem não importa. */
    @SqsListener("verificacoes")
    void verificacao(String mensagem) {
        log.info("Verificando sensores em silêncio");
        sensores.verificarSilencio();
    }
}
