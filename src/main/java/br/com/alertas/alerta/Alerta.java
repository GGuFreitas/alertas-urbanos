package br.com.alertas.alerta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Só leitura: quem grava é {@link AlertaRepository#inserir}. */
@Entity
@Immutable
@Table(name = "alerta")
class Alerta {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoAlerta tipo;

    @Column(name = "regiao_id", nullable = false)
    private UUID regiaoId;

    @Column(name = "origem_id", nullable = false)
    private UUID origemId;

    @Column(nullable = false, length = 500)
    private String mensagem;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Alerta() {
    }

    AlertaEvento paraEvento() {
        return new AlertaEvento(id, tipo, regiaoId, origemId, mensagem, criadoEm);
    }
}
