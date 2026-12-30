package br.com.alertas.regiao;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegiaoRepository extends JpaRepository<Regiao, UUID> {

    boolean existsByNomeIgnoreCaseAndUf(String nome, String uf);
}
