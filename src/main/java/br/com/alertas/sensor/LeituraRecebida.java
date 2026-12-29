package br.com.alertas.sensor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Mensagem da fila "leituras". */
record LeituraRecebida(UUID id, String sensor, BigDecimal valor, Instant medidaEm) {
}
