package br.com.alertas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.com.alertas.auth.LimpezaDeSessoes;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

class SessaoIT extends AmbienteIT {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    LimpezaDeSessoes limpeza;

    @Test
    void renovarTrocaOsDoisTokens() throws Exception {
        String primeiro = entrar("sessao1@teste.dev");
        String resposta = renovar(primeiro, 200);
        assertNotEquals(primeiro, refresh(resposta));
        enviar(get("/api/regioes"), JsonPath.read(resposta, "$.token"), "", 200);
        renovar(refresh(resposta), 200);
    }

    @Test
    void reusarTokenAntigoEncerraASessaoInteira() throws Exception {
        String roubado = entrar("sessao2@teste.dev");
        String atual = refresh(renovar(roubado, 200));
        String outraSessao = refresh(respostaDoLogin("sessao2@teste.dev"));

        renovar(roubado, 401);
        renovar(atual, 401);
        renovar(outraSessao, 200); // outro login do mesmo usuário continua valendo
    }

    @Test
    void sairInvalidaORefreshToken() throws Exception {
        String token = entrar("sessao3@teste.dev");
        enviar(post("/api/auth/sair"), null, corpo(token), 204);
        renovar(token, 401);
        enviar(post("/api/auth/sair"), null, corpo("nao-existe"), 204);
    }

    @Test
    void expiradoERecusadoEDepoisApagado() throws Exception {
        String token = entrar("sessao4@teste.dev");
        String doUsuario = " WHERE usuario_id = (SELECT id FROM usuario WHERE email = 'sessao4@teste.dev')";
        jdbc.update("UPDATE refresh_token SET expira_em = now() - interval '1 second'" + doUsuario);
        renovar(token, 401);
        limpeza.apagarExpirados();
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM refresh_token" + doUsuario, Integer.class));
    }

    @Test
    void renovarNaoEstendeOPrazoDoLogin() throws Exception {
        renovar(entrar("sessao5@teste.dev"), 200);
        assertEquals(1, jdbc.queryForObject("""
                SELECT max(prazos) FROM (
                    SELECT count(DISTINCT expira_em) AS prazos FROM refresh_token
                    WHERE usuario_id = (SELECT id FROM usuario WHERE email = 'sessao5@teste.dev')
                    GROUP BY sessao_id HAVING count(*) = 2) sessoes_renovadas
                """, Integer.class));
    }

    @Test
    void bancoNaoGuardaOToken() throws Exception {
        String token = entrar("sessao6@teste.dev");
        assertEquals(0, jdbc.queryForObject(
                "SELECT count(*) FROM refresh_token t WHERE t::text LIKE ?", Integer.class, "%" + token + "%"));
    }

    @Test
    void duasRenovacoesAoMesmoTempoSoUmaPassa() throws Exception {
        String token = entrar("sessao7@teste.dev");
        Callable<Integer> tentativa = () -> mvc.perform(post("/api/auth/renovar")
                .contentType(MediaType.APPLICATION_JSON).content(corpo(token))).andReturn().getResponse().getStatus();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var status = executor.invokeAll(List.of(tentativa, tentativa)).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).sorted().toList();
            assertEquals(List.of(200, 401), status);
        }
    }

    @Test
    void senhaMaiorQueOLimiteDoBcryptRecebe400() throws Exception {
        String corpo = "{\"nome\":\"Ana\",\"email\":\"acento@teste.dev\",\"senha\":\"%s\"}";
        enviar(post("/api/auth/registro"), null, corpo.formatted("ã".repeat(40)), 400);
        enviar(post("/api/auth/registro"), null, corpo.formatted("ã".repeat(36)), 201);
    }

    private String entrar(String email) throws Exception {
        cidadao(email);
        return refresh(respostaDoLogin(email));
    }

    private String respostaDoLogin(String email) throws Exception {
        return enviar(post("/api/auth/login"), null,
                "{\"email\":\"%s\",\"senha\":\"senha-da-ana\"}".formatted(email), 200);
    }

    private String renovar(String token, int esperado) throws Exception {
        return enviar(post("/api/auth/renovar"), null, corpo(token), esperado);
    }

    private static String refresh(String json) {
        return JsonPath.read(json, "$.refreshToken");
    }

    private static String corpo(String token) {
        return "{\"refreshToken\":\"" + token + "\"}";
    }
}
