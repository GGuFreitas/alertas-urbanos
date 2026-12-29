package br.com.alertas.alerta;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Padrão outbox: guarda o evento no banco, e o {@link PublicadorDeEventos} envia depois. */
@Component
public class CaixaDeSaida {

    private final EntityManager em;
    private final JsonMapper json;

    public CaixaDeSaida(EntityManager em, JsonMapper json) {
        this.em = em;
        this.json = json;
    }

    /** MANDATORY: fora da transação de quem chama, a garantia do outbox não existiria. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(TipoAlerta tipo, UUID regiaoId, UUID origemId, String mensagem) {
        var evento = new AlertaEvento(UUID.randomUUID(), tipo, regiaoId, origemId, mensagem, Instant.now());
        em.persist(new EventoSaida(evento.id(), tipo, json.writeValueAsString(evento), evento.criadoEm()));
    }
}
