package br.com.alertas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Sobe a aplicação inteira contra um PostgreSQL de verdade em container. Precisa do Docker ligado. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.jwt.secret=chave-de-teste-com-mais-de-32-bytes-0123456789",
        "app.operador-inicial.email=operador@teste.dev",
        "app.operador-inicial.senha=operador123"
})
class FluxoCompletoIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    MockMvc mvc;

    @Test
    void cidadaoRegistraEOperadorResolve() throws Exception {
        enviar(post("/api/auth/registro"), null,
                "{\"nome\":\"Ana\",\"email\":\"ana@teste.dev\",\"senha\":\"senha-da-ana\"}", 201);
        String ana = login("ana@teste.dev", "senha-da-ana");
        String operador = login("operador@teste.dev", "operador123");

        String regiaoJson = "{\"nome\":\"Alto Tietê\",\"uf\":\"SP\"}";
        enviar(post("/api/regioes"), ana, regiaoJson, 403);
        String regiaoId = JsonPath.read(enviar(post("/api/regioes"), operador, regiaoJson, 201), "$.id");
        enviar(post("/api/regioes"), operador, regiaoJson, 409);

        String ocorrencia = """
                {"regiaoId":"%s","tipo":"NIVEL_RIO","severidade":"CRITICA","descricao":"Rio acima da cota"}
                """.formatted(regiaoId);
        String id = JsonPath.read(enviar(post("/api/ocorrencias"), ana, ocorrencia, 201), "$.id");

        enviar(patch("/api/ocorrencias/{id}/status", id), ana, "{\"status\":\"EM_ANALISE\"}", 403);
        enviar(patch("/api/ocorrencias/{id}/status", id), operador, "{\"status\":\"RESOLVIDA\"}", 409);
        enviar(patch("/api/ocorrencias/{id}/status", id), operador, "{\"status\":\"EM_ANALISE\"}", 200);

        mvc.perform(get("/api/ocorrencias").param("status", "EM_ANALISE").param("regiaoId", regiaoId)
                        .header("Authorization", "Bearer " + ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].regiao").value("Alto Tietê"));
    }

    @Test
    void semTokenRecebe401() throws Exception {
        mvc.perform(get("/api/ocorrencias")).andExpect(status().isUnauthorized());
    }

    @Test
    void probesFicamAbertas() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    private String login(String email, String senha) throws Exception {
        String corpo = "{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha);
        return JsonPath.read(enviar(post("/api/auth/login"), null, corpo, 200), "$.token");
    }

    private String enviar(MockHttpServletRequestBuilder req, String token, String corpo, int esperado)
            throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().is(esperado))
                .andReturn().getResponse().getContentAsString();
    }
}
