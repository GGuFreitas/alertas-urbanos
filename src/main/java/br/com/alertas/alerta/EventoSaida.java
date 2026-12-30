package br.com.alertas.alerta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evento_saida")
class EventoSaida {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 40)
    private TipoAlerta tipo;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String conteudo;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "publicado_em")
    private Instant publicadoEm;

    protected EventoSaida() {
    }

    EventoSaida(UUID id, TipoAlerta tipo, String conteudo, Instant criadoEm) {
        this.id = id;
        this.tipo = tipo;
        this.conteudo = conteudo;
        this.criadoEm = criadoEm;
    }

    void marcarPublicado() {
        this.publicadoEm = Instant.now();
    }

    UUID getId() {
        return id;
    }

    TipoAlerta getTipo() {
        return tipo;
    }

    String getConteudo() {
        return conteudo;
    }
}
