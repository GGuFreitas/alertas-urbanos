package br.com.alertas.funcoes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/** GET /status, aberto ao público: só contagens por região, sem descrição nem autor. */
public class StatusHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    // O próprio PostgreSQL monta o JSON, e a função não precisa de biblioteca para isso.
    private static final String CONSULTA = """
            SELECT coalesce(json_agg(t ORDER BY t.uf, t.regiao), '[]')::text
            FROM (SELECT r.uf, r.nome AS regiao, count(o.id) AS abertas
                  FROM regiao r
                  LEFT JOIN ocorrencia o ON o.regiao_id = r.id AND o.status IN ('ABERTA', 'EM_ANALISE')
                  GROUP BY r.id, r.uf, r.nome) t
            """;

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent evento, Context contexto) {
        try (Connection banco = Ambiente.banco()) {
            return resposta(200, consultar(banco));
        } catch (SQLException e) {
            contexto.getLogger().log("Falha ao ler o banco: " + e);
            return resposta(503, "{\"erro\":\"Indisponível no momento\"}");
        }
    }

    static String consultar(Connection banco) throws SQLException {
        try (var consulta = banco.createStatement(); var linhas = consulta.executeQuery(CONSULTA)) {
            linhas.next();
            return linhas.getString(1);
        }
    }

    private static APIGatewayV2HTTPResponse resposta(int codigo, String corpo) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(codigo)
                .withHeaders(Map.of(
                        "Content-Type", "application/json; charset=utf-8",
                        "Cache-Control", codigo == 200 ? "public, max-age=30" : "no-store"))
                .withBody(corpo)
                .build();
    }
}
