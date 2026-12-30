package br.com.alertas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * API e worker no mesmo processo, contra PostgreSQL e Floci de verdade. Os containers sobem uma vez para todas
 * as classes, e o Testcontainers os remove no fim. Precisa do Docker ligado.
 */
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.jwt.secret=chave-de-teste-com-mais-de-32-bytes-0123456789",
        "app.operador-inicial.email=operador@teste.dev",
        "app.operador-inicial.senha=operador123",
        "app.worker.ativo=true",
        "app.alertas.topico-arn=arn:aws:sns:us-east-1:000000000000:alertas",
        "app.alertas.intervalo-publicacao=200ms",
        "spring.cloud.aws.s3.path-style-access-enabled=true",
        "spring.cloud.aws.region.static=us-east-1",
        "spring.cloud.aws.credentials.access-key=test",
        "spring.cloud.aws.credentials.secret-key=test"
})
abstract class AmbienteIT {

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    static final GenericContainer<?> floci = new GenericContainer<>("floci/floci:2.7.0-compat")
            .withExposedPorts(4566)
            .withEnv("FLOCI_STORAGE_MODE", "memory")
            .withEnv("FLOCI_INIT_HOOKS_TIMEOUT_SECONDS", "120")
            .withCopyFileToContainer(MountableFile.forHostPath("infra/floci/01-eventos.sh", 0755),
                    "/etc/floci/init/ready.d/01-eventos.sh")
            .withCopyFileToContainer(MountableFile.forHostPath("infra/floci/02-buckets.sh", 0755),
                    "/etc/floci/init/ready.d/02-buckets.sh")
            // O healthcheck da imagem passa antes de os scripts terminarem
            .waitingFor(Wait.forSuccessfulCommand("""
                    bash -c "exec 3<>/dev/tcp/127.0.0.1/4566; printf 'GET /_floci/init HTTP/1.0\\r\\n\\r\\n' >&3; \
                    cat <&3" | grep -q '"ready":true'""").withStartupTimeout(Duration.ofMinutes(4)));

    static {
        postgres.start();
        floci.start();
    }

    @DynamicPropertySource
    static void aws(DynamicPropertyRegistry props) {
        String endpoint = "http://" + floci.getHost() + ":" + floci.getMappedPort(4566);
        props.add("spring.cloud.aws.endpoint", () -> endpoint);
        props.add("app.arquivos.endpoint-publico", () -> endpoint);
    }

    @Autowired
    MockMvc mvc;

    String operador() throws Exception {
        return login("operador@teste.dev", "operador123");
    }

    String cidadao(String email) throws Exception {
        enviar(post("/api/auth/registro"), null,
                "{\"nome\":\"Ana\",\"email\":\"%s\",\"senha\":\"senha-da-ana\"}".formatted(email), 201);
        return login(email, "senha-da-ana");
    }

    String criarRegiao(String token, String nome) throws Exception {
        String corpo = "{\"nome\":\"%s\",\"uf\":\"SP\"}".formatted(nome);
        return JsonPath.read(enviar(post("/api/regioes"), token, corpo, 201), "$.id");
    }

    String login(String email, String senha) throws Exception {
        String corpo = "{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha);
        return JsonPath.read(enviar(post("/api/auth/login"), null, corpo, 200), "$.token");
    }

    String enviar(MockHttpServletRequestBuilder req, String token, String corpo, int esperado) throws Exception {
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().is(esperado))
                .andReturn().getResponse().getContentAsString();
    }
}
