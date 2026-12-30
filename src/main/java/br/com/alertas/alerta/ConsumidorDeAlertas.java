package br.com.alertas.alerta;

import io.awspring.cloud.sqs.annotation.SqsListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Recebe do SNS (raw delivery: chega só o nosso JSON) e guarda para a consulta dos operadores. */
@Component
@ConditionalOnProperty("app.worker.ativo")
public class ConsumidorDeAlertas {

    private final AlertaRepository alertas;

    ConsumidorDeAlertas(AlertaRepository alertas) {
        this.alertas = alertas;
    }

    @SqsListener("alertas-notificacoes")
    @Transactional
    public void receber(AlertaEvento e) {
        alertas.inserir(e.id(), e.tipo().name(), e.regiaoId(), e.origemId(), e.mensagem(), e.criadoEm());
    }
}
