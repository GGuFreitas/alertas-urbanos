package br.com.alertas.alerta;

import java.time.Instant;
import java.util.UUID;

/** Mensagem que passa pelo SNS. {@code origemId} é o id da ocorrência ou do sensor. */
record AlertaEvento(UUID id, TipoAlerta tipo, UUID regiaoId, UUID origemId, String mensagem, Instant criadoEm) {
}
