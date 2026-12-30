package br.com.alertas.auth;

import br.com.alertas.comum.CredenciaisInvalidasException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cada refresh token vale uma vez: renovar devolve outro. Se um token já usado aparecer de novo, alguém o copiou,
 * e a sessão inteira é encerrada, porque não dá para saber qual dos dois lados é o dono.
 */
@Service
public class SessaoService {

    record Renovacao(UUID usuarioId, String refreshToken) {
    }

    private final RefreshTokenRepository tokens;
    private final Duration validade;
    private final SecureRandom sorteio = new SecureRandom();

    SessaoService(RefreshTokenRepository tokens, @Value("${app.sessao.validade}") Duration validade) {
        this.tokens = tokens;
        this.validade = validade;
    }

    @Transactional
    public String abrir(UUID usuarioId) {
        return emitir(usuarioId, UUID.randomUUID(), Instant.now().plus(validade));
    }

    /** Sem rollback na recusa: a revogação da sessão precisa ficar gravada. */
    @Transactional(noRollbackFor = CredenciaisInvalidasException.class)
    public Renovacao renovar(String refreshToken) {
        RefreshToken atual = tokens.findByTokenHash(hash(refreshToken)).orElseThrow(SessaoService::recusa);
        if (atual.jaUsado()) {
            tokens.revogarSessao(atual.getSessaoId(), Instant.now());
            throw recusa();
        }
        if (atual.encerrado()) {
            throw recusa();
        }
        atual.marcarUsado();
        // O prazo é o do login: renovar não estende a sessão para sempre.
        return new Renovacao(atual.getUsuarioId(),
                emitir(atual.getUsuarioId(), atual.getSessaoId(), atual.getExpiraEm()));
    }

    /** Não diz se o token existia. */
    @Transactional
    public void encerrar(String refreshToken) {
        tokens.findByTokenHash(hash(refreshToken))
                .ifPresent(t -> tokens.revogarSessao(t.getSessaoId(), Instant.now()));
    }

    private String emitir(UUID usuarioId, UUID sessaoId, Instant expiraEm) {
        byte[] bytes = new byte[32];
        sorteio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(usuarioId, sessaoId, hash(token), expiraEm));
        return token;
    }

    /** SHA-256 basta: são 256 bits aleatórios, e não uma senha que alguém possa adivinhar. */
    static String hash(String token) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // todo JDK tem SHA-256
        }
    }

    private static CredenciaisInvalidasException recusa() {
        return new CredenciaisInvalidasException("Sessão inválida ou expirada. Entre de novo.");
    }
}
