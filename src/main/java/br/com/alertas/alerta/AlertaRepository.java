package br.com.alertas.alerta;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface AlertaRepository extends JpaRepository<Alerta, UUID> {

    /** Devolve 0 quando o alerta já existe. */
    @Modifying
    @Query(value = """
            INSERT INTO alerta (id, tipo, regiao_id, origem_id, mensagem, criado_em)
            VALUES (:id, :tipo, :regiaoId, :origemId, :mensagem, :criadoEm)
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int inserir(UUID id, String tipo, UUID regiaoId, UUID origemId, String mensagem, Instant criadoEm);
}
