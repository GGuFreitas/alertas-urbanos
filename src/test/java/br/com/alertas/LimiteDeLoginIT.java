package br.com.alertas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.com.alertas.auth.LimpezaDiaria;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

/** Limites de application.yml: 5 por conta e IP, 50 por IP, a cada 15 minutos. Cada teste usa IPs próprios. */
class LimiteDeLoginIT extends AmbienteIT {

    private static final String CERTA = "senha-da-ana";

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    LimpezaDiaria limpeza;

    @Test
    void bloqueiaDepoisDeCincoErrosAteComASenhaCerta() throws Exception {
        cidadao("limite1@teste.dev");
        errar("limite1@teste.dev", "198.51.100.1", 5);
        var bloqueado = tentar("limite1@teste.dev", CERTA, "198.51.100.1");
        assertEquals(429, bloqueado.getStatus());
        int espera = Integer.parseInt(bloqueado.getHeader("Retry-After"));
        assertTrue(espera > 0 && espera <= 900, "Retry-After: " + espera);
    }

    @Test
    void errosDeOutroIpNaoTrancamADona() throws Exception {
        cidadao("limite2@teste.dev");
        errar("limite2@teste.dev", "198.51.100.2", 5);
        assertEquals(429, tentar("limite2@teste.dev", "x", "198.51.100.2").getStatus());
        assertEquals(200, tentar("limite2@teste.dev", CERTA, "198.51.100.3").getStatus());
    }

    @Test
    void acertarZeraOsErrosDaConta() throws Exception {
        cidadao("limite3@teste.dev");
        errar("limite3@teste.dev", "198.51.100.4", 4);
        assertEquals(200, tentar("limite3@teste.dev", CERTA, "198.51.100.4").getStatus());
        errar("limite3@teste.dev", "198.51.100.4", 5);
    }

    @Test
    void mudarMaiusculasNoEmailNaoBurlaOLimite() throws Exception {
        errar("limite4@teste.dev", "198.51.100.5", 5);
        assertEquals(429, tentar(" LIMITE4@Teste.dev", "x", "198.51.100.5").getStatus());
    }

    @Test
    void bloqueiaOIpQueTestaMuitasContas() throws Exception {
        for (int i = 0; i < 50; i++) {
            errar("spray" + i + "@teste.dev", "198.51.100.6", 1);
        }
        assertEquals(429, tentar("spray-outra@teste.dev", "x", "198.51.100.6").getStatus());
    }

    @Test
    void rajadaSimultaneaNaoPassaDoLimite() throws Exception {
        Callable<Integer> tentativa = () -> tentar("limite5@teste.dev", "x", "198.51.100.7").getStatus();
        List<Integer> status = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> f : executor.invokeAll(Collections.nCopies(20, tentativa))) {
                status.add(f.get());
            }
        }
        assertEquals(5, Collections.frequency(status, 401));
        assertEquals(15, Collections.frequency(status, 429));
    }

    @Test
    void liberaQuandoAJanelaPassaEDepoisLimpa() throws Exception {
        errar("limite6@teste.dev", "198.51.100.8", 5);
        assertEquals(429, tentar("limite6@teste.dev", "x", "198.51.100.8").getStatus());
        jdbc.update("UPDATE tentativa_login SET inicio = inicio - interval '16 minutes'");
        assertEquals(401, tentar("limite6@teste.dev", "x", "198.51.100.8").getStatus());

        jdbc.update("UPDATE tentativa_login SET inicio = inicio - interval '16 minutes'");
        limpeza.apagarExpirados();
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM tentativa_login", Integer.class));
    }

    private void errar(String email, String ip, int vezes) throws Exception {
        for (int i = 0; i < vezes; i++) {
            assertEquals(401, tentar(email, "errada", ip).getStatus());
        }
    }

    private MockHttpServletResponse tentar(String email, String senha, String ip) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andReturn().getResponse();
    }
}
