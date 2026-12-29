package br.com.alertas.sensor;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SensorRepository extends JpaRepository<Sensor, UUID> {

    boolean existsByCodigo(String codigo);

    /** Trava a linha: duas leituras do mesmo sensor ao mesmo tempo gerariam dois alertas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Sensor> findByCodigo(String codigo);

    /** Sensor que nunca enviou nada conta a partir do cadastro. */
    @Query(value = """
            SELECT * FROM sensor
            WHERE NOT silencioso AND coalesce(ultima_leitura_em, criado_em) < :limite
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Sensor> travarSemLeituraDesde(Instant limite);

    /** Devolve 0 quando a leitura já foi gravada (mensagem repetida). */
    @Modifying
    @Query(value = """
            INSERT INTO leitura (id, sensor_id, valor, medida_em)
            VALUES (:id, :sensorId, :valor, :medidaEm)
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int inserirLeitura(UUID id, UUID sensorId, BigDecimal valor, Instant medidaEm);
}
