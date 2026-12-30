package br.com.alertas.foto;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "foto")
class Foto {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ocorrencia_id", nullable = false)
    private UUID ocorrenciaId;

    @Column(name = "autor_id", nullable = false)
    private UUID autorId;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    protected Foto() {
    }

    Foto(UUID ocorrenciaId, UUID autorId) {
        this.ocorrenciaId = ocorrenciaId;
        this.autorId = autorId;
        this.criadaEm = Instant.now();
    }

    static String prefixo(UUID ocorrenciaId) {
        return "ocorrencias/" + ocorrenciaId + "/";
    }

    /** A mesma chave vale nos dois buckets: o de fotos e o de miniaturas. */
    String chave() {
        return prefixo(ocorrenciaId) + id;
    }

    UUID getId() {
        return id;
    }

    Instant getCriadaEm() {
        return criadaEm;
    }
}
