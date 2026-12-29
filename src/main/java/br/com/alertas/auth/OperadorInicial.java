package br.com.alertas.auth;

import br.com.alertas.comum.ConflitoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/** Cria o primeiro operador a partir de variáveis de ambiente, se ele ainda não existir. */
@Component
class OperadorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OperadorInicial.class);

    private final AuthService auth;
    private final String email;
    private final String senha;

    OperadorInicial(AuthService auth,
            @Value("${app.operador-inicial.email:}") String email,
            @Value("${app.operador-inicial.senha:}") String senha) {
        this.auth = auth;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || senha.isBlank()) {
            return;
        }
        try {
            auth.registrar("Operador inicial", email, senha, Papel.OPERADOR);
            log.info("Operador inicial criado");
        } catch (ConflitoException | DataIntegrityViolationException e) {
            // Com 2 réplicas no Kubernetes, as duas podem tentar ao mesmo tempo. Uma ganha, a outra segue.
            log.info("Operador inicial já existe");
        }
    }
}
