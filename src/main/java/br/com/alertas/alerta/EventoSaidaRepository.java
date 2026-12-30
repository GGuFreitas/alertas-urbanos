package br.com.alertas.alerta;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface EventoSaidaRepository extends JpaRepository<EventoSaida, UUID> {

    /** SKIP LOCKED: cada réplica do worker pega eventos diferentes, sem esperar pela outra. */
    @Query(value = """
            SELECT * FROM evento_saida
            WHERE publicado_em IS NULL
            ORDER BY criado_em
            LIMIT 20
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EventoSaida> travarPendentes();
}
