package br.com.alertas.auth;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** O que venceu já é ignorado. Isto só impede as tabelas de crescer sem fim. */
@Component
@ConditionalOnProperty("app.worker.ativo")
public class LimpezaDiaria {

    private static final Logger log = LoggerFactory.getLogger(LimpezaDiaria.class);

    private final RefreshTokenRepository tokens;
    private final LimiteDeLogin limite;

    LimpezaDiaria(RefreshTokenRepository tokens, LimiteDeLogin limite) {
        this.tokens = tokens;
        this.limite = limite;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void apagarExpirados() {
        log.info("Apagados: {} refresh tokens e {} contagens de login",
                tokens.apagarExpiradosAntesDe(Instant.now()), limite.apagarVencidas());
    }
}
