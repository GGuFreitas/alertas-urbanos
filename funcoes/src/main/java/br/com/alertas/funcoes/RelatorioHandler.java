package br.com.alertas.funcoes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Gera o CSV de um mês, com uma linha por região. Agendada para o dia 1, sem entrada, faz o mês anterior.
 * Para refazer outro mês, invoque com {@code {"mes":"2026-11"}}: o arquivo é substituído.
 */
public class RelatorioHandler implements RequestHandler<Map<String, String>, String> {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private static final String CONSULTA = """
            WITH periodo AS (SELECT ?::timestamptz AS inicio, ?::timestamptz AS fim)
            SELECT r.uf, r.nome,
                   count(o.id),
                   count(o.id) FILTER (WHERE o.severidade = 'CRITICA'),
                   count(o.id) FILTER (WHERE o.status IN ('ABERTA', 'EM_ANALISE')),
                   count(o.id) FILTER (WHERE o.status = 'RESOLVIDA'),
                   count(o.id) FILTER (WHERE o.status = 'DESCARTADA'),
                   (SELECT count(*) FROM alerta a
                     WHERE a.regiao_id = r.id AND a.criado_em >= p.inicio AND a.criado_em < p.fim)
            FROM regiao r
            CROSS JOIN periodo p
            LEFT JOIN ocorrencia o ON o.regiao_id = r.id AND o.criada_em >= p.inicio AND o.criada_em < p.fim
            GROUP BY r.id, r.uf, r.nome, p.inicio, p.fim
            ORDER BY r.uf, r.nome
            """;

    private final S3Client s3 = Ambiente.s3();
    private final String bucket = Ambiente.obrigatoria("BUCKET_RELATORIOS");

    @Override
    public String handleRequest(Map<String, String> entrada, Context contexto) {
        String pedido = entrada == null ? null : entrada.get("mes");
        YearMonth mes = pedido == null ? YearMonth.now(FUSO).minusMonths(1) : YearMonth.parse(pedido);
        String chave = "ocorrencias-" + mes + ".csv";
        try (Connection banco = Ambiente.banco()) {
            String csv = gerar(banco, mes);
            s3.putObject(p -> p.bucket(bucket).key(chave).contentType("text/csv; charset=utf-8"),
                    RequestBody.fromString(csv));
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao ler o banco", e);
        }
        return chave;
    }

    static String gerar(Connection banco, YearMonth mes) throws SQLException {
        var csv = new StringBuilder("uf,regiao,ocorrencias,criticas,em_aberto,resolvidas,descartadas,alertas\n");
        try (var consulta = banco.prepareStatement(CONSULTA)) {
            consulta.setObject(1, mes.atDay(1).atStartOfDay(FUSO).toOffsetDateTime());
            consulta.setObject(2, mes.plusMonths(1).atDay(1).atStartOfDay(FUSO).toOffsetDateTime());
            try (var linhas = consulta.executeQuery()) {
                while (linhas.next()) {
                    csv.append(linhas.getString(1)).append(',').append(texto(linhas.getString(2)));
                    for (int coluna = 3; coluna <= 8; coluna++) {
                        csv.append(',').append(linhas.getLong(coluna));
                    }
                    csv.append('\n');
                }
            }
        }
        return csv.toString();
    }

    /** O apóstrofo impede que a planilha execute um nome que comece como fórmula. */
    static String texto(String valor) {
        String seguro = valor.matches("(?s)[=+\\-@\\t\\r].*") ? "'" + valor : valor;
        return '"' + seguro.replace("\"", "\"\"") + '"';
    }
}
