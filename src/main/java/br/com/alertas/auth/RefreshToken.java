package br.com.alertas.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_token")
class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Column(name = "sessao_id", nullable = false, updatable = false)
    private UUID sessaoId;

    @Column(name = "token_hash", nullable = false, updatable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false, updatable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    protected RefreshToken() {
    }

    RefreshToken(UUID usuarioId, UUID sessaoId, String tokenHash, Instant expiraEm) {
        this.usuarioId = usuarioId;
        this.sessaoId = sessaoId;
        this.tokenHash = tokenHash;
        this.criadoEm = Instant.now();
        this.expiraEm = expiraEm;
    }

    boolean encerrado() {
        return revogadoEm != null || !Instant.now().isBefore(expiraEm);
    }

    boolean jaUsado() {
        return usadoEm != null;
    }

    void marcarUsado() {
        this.usadoEm = Instant.now();
    }

    UUID getUsuarioId() {
        return usuarioId;
    }

    UUID getSessaoId() {
        return sessaoId;
    }

    Instant getExpiraEm() {
        return expiraEm;
    }
}
