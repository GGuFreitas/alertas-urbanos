package br.com.alertas.alerta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sns.SnsClient;

/**
 * Envia ao SNS o que está na caixa de saída. A entrega é "pelo menos uma vez": se o processo cair entre
 * publicar e confirmar no banco, o evento sai de novo. Por isso quem consome precisa ser idempotente.
 */
@Component
@EnableScheduling
@ConditionalOnProperty("app.worker.ativo")
public class PublicadorDeEventos {

    private static final Logger log = LoggerFactory.getLogger(PublicadorDeEventos.class);

    private final EventoSaidaRepository eventos;
    private final SnsClient sns;
    private final String topicoArn;

    PublicadorDeEventos(EventoSaidaRepository eventos, SnsClient sns,
            @Value("${app.alertas.topico-arn}") String topicoArn) {
        this.eventos = eventos;
        this.sns = sns;
        this.topicoArn = topicoArn;
    }

    @Scheduled(fixedDelayString = "${app.alertas.intervalo-publicacao}")
    @Transactional
    public void publicarPendentes() {
        for (EventoSaida evento : eventos.travarPendentes()) {
            try {
                // O assunto (usado no e-mail) só aceita ASCII, até 100 caracteres.
                sns.publish(p -> p.topicArn(topicoArn)
                        .subject("Alertas Urbanos: " + evento.getTipo())
                        .message(evento.getConteudo()));
            } catch (SdkException e) {
                // Para aqui, sem desfazer os que já saíram. O resto vai na próxima rodada.
                log.warn("SNS indisponível, evento {} fica para depois", evento.getId(), e);
                return;
            }
            evento.marcarPublicado();
        }
    }
}
