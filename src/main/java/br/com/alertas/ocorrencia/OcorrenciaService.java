package br.com.alertas.ocorrencia;

import br.com.alertas.comum.NaoEncontradoException;
import br.com.alertas.regiao.Regiao;
import br.com.alertas.regiao.RegiaoRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OcorrenciaService {

    private final OcorrenciaRepository ocorrencias;
    private final RegiaoRepository regioes;

    public OcorrenciaService(OcorrenciaRepository ocorrencias, RegiaoRepository regioes) {
        this.ocorrencias = ocorrencias;
        this.regioes = regioes;
    }

    @Transactional
    public Ocorrencia registrar(UUID autorId, UUID regiaoId, TipoOcorrencia tipo, Severidade severidade,
            String descricao) {
        Regiao regiao = regioes.findById(regiaoId)
                .orElseThrow(() -> new NaoEncontradoException("Região não encontrada"));
        // FASE 2: é aqui que ocorrências CRITICA vão publicar um evento para virar alerta.
        return ocorrencias.save(new Ocorrencia(regiao, autorId, tipo, severidade, descricao));
    }

    @Transactional(readOnly = true)
    public Ocorrencia buscar(UUID id) {
        return ocorrencias.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Ocorrência não encontrada"));
    }

    @Transactional(readOnly = true)
    public Page<Ocorrencia> listar(UUID regiaoId, StatusOcorrencia status, Severidade severidade, Pageable pagina) {
        Specification<Ocorrencia> filtro = (root, query, cb) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (regiaoId != null) {
                condicoes.add(cb.equal(root.get("regiao").get("id"), regiaoId));
            }
            if (status != null) {
                condicoes.add(cb.equal(root.get("status"), status));
            }
            if (severidade != null) {
                condicoes.add(cb.equal(root.get("severidade"), severidade));
            }
            return cb.and(condicoes.toArray(Predicate[]::new));
        };
        return ocorrencias.findAll(filtro, pagina);
    }

    @Transactional
    public Ocorrencia mudarStatus(UUID id, StatusOcorrencia novo) {
        Ocorrencia ocorrencia = buscar(id);
        ocorrencia.mudarStatus(novo);
        return ocorrencia; // o Hibernate grava a alteração no commit
    }
}
