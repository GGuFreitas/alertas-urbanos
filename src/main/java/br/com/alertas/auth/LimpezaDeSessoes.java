package br.com.alertas.auth;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Token expirado já é recusado. Isto só impede a tabela de crescer sem fim. */
@Component
@ConditionalOnProperty("app.worker.ativo")
public class LimpezaDeSessoes {

    private static final Logger log = LoggerFactory.getLogger(LimpezaDeSessoes.class);

    private final RefreshTokenRepository tokens;

    LimpezaDeSessoes(RefreshTokenRepository tokens) {
        this.tokens = tokens;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void apagarExpirados() {
        log.info("{} refresh tokens expirados apagados", tokens.apagarExpiradosAntesDe(Instant.now()));
    }
}
