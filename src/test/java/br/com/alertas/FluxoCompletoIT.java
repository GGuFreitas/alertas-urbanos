package br.com.alertas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

class FluxoCompletoIT extends AmbienteIT {

    @Test
    void cidadaoRegistraEOperadorResolve() throws Exception {
        String ana = cidadao("ana@teste.dev");
        String operador = operador();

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
}
