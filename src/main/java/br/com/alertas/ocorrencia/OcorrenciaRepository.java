package br.com.alertas.ocorrencia;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** O EntityGraph traz a região no mesmo SELECT e evita o problema N+1. */
public interface OcorrenciaRepository
        extends JpaRepository<Ocorrencia, UUID>, JpaSpecificationExecutor<Ocorrencia> {

    @Override
    @EntityGraph(attributePaths = "regiao")
    Page<Ocorrencia> findAll(Specification<Ocorrencia> filtro, Pageable pagina);

    @Override
    @EntityGraph(attributePaths = "regiao")
    Optional<Ocorrencia> findById(UUID id);
}
