package br.com.alertas;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/** Só o lado da API. A Lambda de miniatura é testada em funcoes/ e em scripts/ponta-a-ponta.sh. */
class ArquivosIT extends AmbienteIT {

    private static final byte[] FOTO = {1, 2, 3, 4};

    @Autowired
    S3Client s3;

    @Test
    void enviaEBaixaFotoPorUrlAssinada() throws Exception {
        String ana = cidadao("ana.fotos@teste.dev");
        String ocorrencia = criarOcorrencia(ana, "Fotos 1");
        String fotos = "/api/ocorrencias/" + ocorrencia + "/fotos";

        String envio = enviar(post(fotos), ana, "{\"tipo\":\"image/png\",\"tamanho\":4}", 201);
        assertNull(JsonPath.read(enviar(get(fotos), ana, "", 200), "$[0].url"));

        try (var http = HttpClient.newHttpClient()) {
            var put = HttpRequest.newBuilder(URI.create(JsonPath.read(envio, "$.url")))
                    .header("Content-Type", "image/png").PUT(HttpRequest.BodyPublishers.ofByteArray(FOTO)).build();
            assertEquals(200, http.send(put, BodyHandlers.discarding()).statusCode());

            String lista = enviar(get(fotos), ana, "", 200);
            assertNull(JsonPath.read(lista, "$[0].miniaturaUrl"));
            var baixar = HttpRequest.newBuilder(URI.create(JsonPath.read(lista, "$[0].url"))).build();
            assertArrayEquals(FOTO, http.send(baixar, BodyHandlers.ofByteArray()).body());
        }

        s3.putObject(p -> p.bucket("alertas-miniaturas-000000000000")
                .key("ocorrencias/" + ocorrencia + "/" + JsonPath.read(envio, "$.id")), RequestBody.fromBytes(FOTO));
        assertNotNull(JsonPath.read(enviar(get(fotos), ana, "", 200), "$[0].miniaturaUrl"));
    }

    @Test
    void soAutorOuOperadorEnviaFoto() throws Exception {
        String ana = cidadao("ana.dona@teste.dev");
        String bia = cidadao("bia@teste.dev");
        String fotos = "/api/ocorrencias/" + criarOcorrencia(ana, "Fotos 2") + "/fotos";
        String corpo = "{\"tipo\":\"image/jpeg\",\"tamanho\":10}";
        enviar(post(fotos), bia, corpo, 403);
        enviar(post(fotos), operador(), corpo, 201);
        enviar(post(fotos), ana, "{\"tipo\":\"text/html\",\"tamanho\":10}", 400);
        enviar(post(fotos), ana, "{\"tipo\":\"image/png\",\"tamanho\":99999999}", 400);
        for (int i = 1; i < 10; i++) {
            enviar(post(fotos), ana, corpo, 201);
        }
        enviar(post(fotos), ana, corpo, 409);
    }

    @Test
    void relatorioSoParaOperador() throws Exception {
        s3.putObject(p -> p.bucket("alertas-relatorios-000000000000").key("ocorrencias-2026-01.csv"),
                RequestBody.fromString("uf\n"));
        enviar(get("/api/relatorios/2026-01"), cidadao("ana.relatorio@teste.dev"), "", 403);
        String json = enviar(get("/api/relatorios/2026-01"), operador(), "", 200);
        assertEquals("2026-01", JsonPath.read(json, "$.mes"));
        enviar(get("/api/relatorios/2020-01"), operador(), "", 404);
        enviar(get("/api/relatorios/janeiro"), operador(), "", 400);
    }

    private String criarOcorrencia(String token, String regiao) throws Exception {
        String corpo = "{\"regiaoId\":\"%s\",\"tipo\":\"NIVEL_RIO\",\"severidade\":\"BAIXA\",\"descricao\":\"Teste\"}"
                .formatted(criarRegiao(operador(), regiao));
        return JsonPath.read(enviar(post("/api/ocorrencias"), token, corpo, 201), "$.id");
    }
}
