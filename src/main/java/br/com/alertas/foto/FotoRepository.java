package br.com.alertas.foto;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface FotoRepository extends JpaRepository<Foto, UUID> {

    List<Foto> findByOcorrenciaIdOrderByCriadaEm(UUID ocorrenciaId);

    int countByOcorrenciaId(UUID ocorrenciaId);
}
