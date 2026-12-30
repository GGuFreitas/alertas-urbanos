package br.com.alertas.sensor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sensor")
public class Sensor {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String codigo;

    @Column(name = "regiao_id", nullable = false)
    private UUID regiaoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoSensor tipo;

    @Column(name = "limite_alerta", nullable = false, precision = 12, scale = 3)
    private BigDecimal limiteAlerta;

    @Column(name = "ultimo_valor", precision = 12, scale = 3)
    private BigDecimal ultimoValor;

    @Column(name = "ultima_leitura_em")
    private Instant ultimaLeituraEm;

    @Column(name = "em_alerta", nullable = false)
    private boolean emAlerta;

    @Column(nullable = false)
    private boolean silencioso;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected Sensor() {
    }

    public Sensor(String codigo, UUID regiaoId, TipoSensor tipo, BigDecimal limiteAlerta) {
        this.codigo = codigo;
        this.regiaoId = regiaoId;
        this.tipo = tipo;
        this.limiteAlerta = limiteAlerta;
        this.criadoEm = Instant.now();
    }

    /**
     * Atualiza o estado e diz se é hora de alertar: só na passagem de normal para crítico, para uma enchente
     * não gerar um alerta por leitura. A SQS não garante ordem, então leitura mais antiga que a última é ignorada.
     */
    public boolean registrar(BigDecimal valor, Instant medidaEm) {
        if (ultimaLeituraEm != null && !medidaEm.isAfter(ultimaLeituraEm)) {
            return false;
        }
        boolean critico = valor.compareTo(limiteAlerta) >= 0;
        boolean virouCritico = critico && !emAlerta;
        this.ultimoValor = valor;
        this.ultimaLeituraEm = medidaEm;
        this.emAlerta = critico;
        this.silencioso = false;
        return virouCritico;
    }

    public void marcarSilencioso() {
        this.silencioso = true;
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public UUID getRegiaoId() {
        return regiaoId;
    }

    public TipoSensor getTipo() {
        return tipo;
    }

    public BigDecimal getLimiteAlerta() {
        return limiteAlerta;
    }

    public BigDecimal getUltimoValor() {
        return ultimoValor;
    }

    public Instant getUltimaLeituraEm() {
        return ultimaLeituraEm;
    }

    public boolean isEmAlerta() {
        return emAlerta;
    }

    public boolean isSilencioso() {
        return silencioso;
    }
}
