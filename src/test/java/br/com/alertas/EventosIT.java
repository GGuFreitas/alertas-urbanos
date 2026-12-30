package br.com.alertas;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

class EventosIT extends AmbienteIT {

    private static final Instant INICIO = Instant.now().minusSeconds(600);

    @Autowired
    SqsTemplate sqs;
    @Autowired
    SqsAsyncClient sqsClient;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void alertaSoNaPassagemParaCritico() throws Exception {
        String operador = operador();
        String sensorId = criarSensor(operador, "Vale do Paraíba", "RIO-01");

        UUID repetida = UUID.randomUUID();
        leitura(operador, repetida, "RIO-01", "5.2", 1);
        esperarLeituras(sensorId, 1);
        leitura(operador, repetida, "RIO-01", "5.2", 1);              // mesma mensagem de novo
        leitura(operador, UUID.randomUUID(), "RIO-01", "6.0", 2);     // continua crítico
        esperarLeituras(sensorId, 2);
        esperarAlertas(operador, sensorId, 1);

        leitura(operador, UUID.randomUUID(), "RIO-01", "1.0", 3);     // voltou ao normal
        esperarLeituras(sensorId, 3);
        leitura(operador, UUID.randomUUID(), "RIO-01", "4.0", 4);     // igual ao limite: crítico outra vez
        esperarAlertas(operador, sensorId, 2);
        filaVazia("leituras");
        esperarLeituras(sensorId, 4);
        assertEquals(2, alertas(operador, sensorId).size());
    }

    @Test
    void ocorrenciaCriticaViraAlertaEAsOutrasNao() throws Exception {
        String operador = operador();
        String regiaoId = criarRegiao(operador, "Baixada Santista");
        String corpo = "{\"regiaoId\":\"%s\",\"tipo\":\"NIVEL_RIO\",\"severidade\":\"%s\",\"descricao\":\"Teste\"}";
        String alta = JsonPath.read(
                enviar(post("/api/ocorrencias"), operador, corpo.formatted(regiaoId, "ALTA"), 201), "$.id");
        String critica = JsonPath.read(
                enviar(post("/api/ocorrencias"), operador, corpo.formatted(regiaoId, "CRITICA"), 201), "$.id");

        esperarAlertas(operador, critica, 1);
        assertEquals(0, alertas(operador, alta).size());
    }

    @Test
    void sensorEmSilencioAlertaUmaVez() throws Exception {
        String operador = operador();
        String sensorId = criarSensor(operador, "Litoral Norte", "AR-01");
        jdbc.update("UPDATE sensor SET criado_em = now() - interval '1 hour' WHERE id = ?::uuid", sensorId);

        sqs.send("verificacoes", "{}");
        esperarAlertas(operador, sensorId, 1);
        sqs.send("verificacoes", "{}");
        filaVazia("verificacoes");
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM evento_saida WHERE conteudo LIKE ?", Integer.class, "%" + sensorId + "%"));
    }

    @Test
    void leituraDeSensorDesconhecidoVaiParaADlq() throws Exception {
        // Volta para a fila em 1 s em vez de 30 s, só para o teste não demorar.
        String url = url("leituras");
        sqsClient.setQueueAttributes(r -> r.queueUrl(url)
                .attributes(Map.of(QueueAttributeName.VISIBILITY_TIMEOUT, "1"))).join();

        leitura(operador(), UUID.randomUUID(), "NAO-EXISTE", "1", 1);

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals(1, mensagens("leituras-dlq")));
        filaVazia("leituras");
    }

    @Test
    void cidadaoNaoEnviaLeituraNemVeAlertas() throws Exception {
        String ana = cidadao("ana.eventos@teste.dev");
        enviar(post("/api/leituras"), ana, corpoLeitura(UUID.randomUUID(), "RIO-01", "9", Instant.now()), 403);
        enviar(post("/api/sensores"), ana, "{}", 403);
        enviar(get("/api/alertas"), ana, "", 403);
    }

    @Test
    void recusaLeituraInvalida() throws Exception {
        String operador = operador();
        Instant futuro = Instant.now().plus(Duration.ofHours(1));
        enviar(post("/api/leituras"), operador, corpoLeitura(UUID.randomUUID(), "RIO-01", "9", futuro), 400);
        enviar(post("/api/leituras"), operador, "{\"sensor\":\"RIO-01\"}", 400);
    }

    private String criarSensor(String token, String regiao, String codigo) throws Exception {
        String corpo = "{\"codigo\":\"%s\",\"regiaoId\":\"%s\",\"tipo\":\"NIVEL_RIO\",\"limiteAlerta\":4}"
                .formatted(codigo, criarRegiao(token, regiao));
        String id = JsonPath.read(enviar(post("/api/sensores"), token, corpo, 201), "$.id");
        enviar(post("/api/sensores"), token, corpo, 409);
        return id;
    }

    private void leitura(String token, UUID id, String sensor, String valor, int minuto) throws Exception {
        enviar(post("/api/leituras"), token,
                corpoLeitura(id, sensor, valor, INICIO.plusSeconds(60L * minuto)), 202);
    }

    private static String corpoLeitura(UUID id, String sensor, String valor, Instant medidaEm) {
        return "{\"id\":\"%s\",\"sensor\":\"%s\",\"valor\":%s,\"medidaEm\":\"%s\"}"
                .formatted(id, sensor, valor, medidaEm);
    }

    private void esperarLeituras(String sensorId, int quantas) {
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(quantas, jdbc.queryForObject(
                "SELECT count(*) FROM leitura WHERE sensor_id = ?::uuid", Integer.class, sensorId)));
    }

    private void esperarAlertas(String token, String origemId, int quantos) {
        await().atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertEquals(quantos, alertas(token, origemId).size()));
    }

    private List<?> alertas(String token, String origemId) throws Exception {
        String json = enviar(get("/api/alertas").param("tamanho", "100"), token, "", 200);
        return JsonPath.read(json, "$.itens[?(@.origemId=='" + origemId + "')]");
    }

    private void filaVazia(String fila) {
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertEquals(0, mensagens(fila)));
    }

    /** Conta também as que estão sendo processadas. */
    private int mensagens(String fila) {
        return sqsClient.getQueueAttributes(r -> r.queueUrl(url(fila)).attributeNames(QueueAttributeName.ALL))
                .join().attributes().entrySet().stream()
                .filter(e -> e.getKey() == QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES
                        || e.getKey() == QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE)
                .mapToInt(e -> Integer.parseInt(e.getValue())).sum();
    }

    private String url(String fila) {
        return sqsClient.getQueueUrl(r -> r.queueName(fila)).join().queueUrl();
    }
}
