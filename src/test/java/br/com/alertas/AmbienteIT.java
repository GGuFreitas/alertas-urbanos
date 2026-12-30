package br.com.alertas;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.File;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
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
import org.testcontainers.images.builder.ImageFromDockerfile;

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

    static final GenericContainer<?> floci = new GenericContainer<>(imagemDoFloci())
            .withExposedPorts(4566)
            // O healthcheck da imagem passa antes de os recursos existirem
            .waitingFor(Wait.forSuccessfulCommand("""
                    bash -c "exec 3<>/dev/tcp/127.0.0.1/4566; printf 'GET /_floci/init HTTP/1.0\\r\\n\\r\\n' >&3; \
                    cat <&3" | grep -q '"ready":true'""").withStartupTimeout(Duration.ofMinutes(5)));

    static {
        postgres.start();
        floci.start();
    }

    /** O mesmo Floci do Compose, sem as funções: os recursos vêm do Terraform que vai para a AWS. */
    private static ImageFromDockerfile imagemDoFloci() {
        var imagem = new ImageFromDockerfile("alertas-floci-teste", false)
                .withFileFromPath("Dockerfile", Path.of("infra/floci/Dockerfile"))
                .withFileFromPath("infra/floci/criar-recursos.sh", Path.of("infra/floci/criar-recursos.sh"))
                .withFileFromPath("config/dev.tfvars", Path.of("config/dev.tfvars"))
                .withTarget("base");
        for (String pasta : List.of("infra/terraform/fase-2-eventos", "infra/terraform/fase-3-serverless")) {
            // Só os arquivos da pasta: .terraform tem centenas de megabytes
            for (File arquivo : new File(pasta).listFiles(File::isFile)) {
                imagem.withFileFromPath(pasta + "/" + arquivo.getName(), arquivo.toPath());
            }
        }
        return imagem;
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
