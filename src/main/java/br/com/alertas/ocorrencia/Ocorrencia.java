package br.com.alertas.ocorrencia;

import br.com.alertas.comum.ConflitoException;
import br.com.alertas.regiao.Regiao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ocorrencia")
public class Ocorrencia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regiao_id", nullable = false)
    private Regiao regiao;

    @Column(name = "autor_id", nullable = false)
    private UUID autorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoOcorrencia tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severidade severidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusOcorrencia status;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    /** Lock otimista: dois operadores mudando a mesma ocorrência não se sobrescrevem. */
    @Version
    @Column(nullable = false)
    private long versao;

    protected Ocorrencia() {
    }

    public Ocorrencia(Regiao regiao, UUID autorId, TipoOcorrencia tipo, Severidade severidade, String descricao) {
        this.regiao = regiao;
        this.autorId = autorId;
        this.tipo = tipo;
        this.severidade = severidade;
        this.descricao = descricao;
        this.status = StatusOcorrencia.ABERTA;
        this.criadaEm = Instant.now();
        this.atualizadaEm = criadaEm;
    }

    public void mudarStatus(StatusOcorrencia novo) {
        if (!status.podeIrPara(novo)) {
            throw new ConflitoException("Não é possível ir de " + status + " para " + novo);
        }
        this.status = novo;
        this.atualizadaEm = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Regiao getRegiao() {
        return regiao;
    }

    public UUID getAutorId() {
        return autorId;
    }

    public TipoOcorrencia getTipo() {
        return tipo;
    }

    public Severidade getSeveridade() {
        return severidade;
    }

    public StatusOcorrencia getStatus() {
        return status;
    }

    public String getDescricao() {
        return descricao;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getAtualizadaEm() {
        return atualizadaEm;
    }
}
