package br.com.alertas.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Falha na subida da aplicação se a chave não existir ou for curta demais. */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, Duration validade) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("app.jwt.secret (JWT_SECRET) precisa de pelo menos 32 bytes");
        }
        if (validade == null) {
            validade = Duration.ofMinutes(15);
        }
    }

    SecretKey chave() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
