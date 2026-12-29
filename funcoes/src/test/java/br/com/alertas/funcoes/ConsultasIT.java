package br.com.alertas.funcoes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.Arrays;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** Roda as consultas contra as migrations de verdade da API, para uma mudança no esquema quebrar aqui. */
class ConsultasIT {

    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    private static Connection banco;

    @BeforeAll
    static void preparar() throws SQLException {
        for (File migration : Arrays.asList(new File("../src/main/resources/db/migration").listFiles())) {
            postgres.withCopyFileToContainer(MountableFile.forHostPath(migration.getPath(), 0644),
                    "/docker-entrypoint-initdb.d/" + migration.getName());
        }
        postgres.start();
        banco = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        try (var s = banco.createStatement()) {
            s.execute("""
                    INSERT INTO usuario VALUES (gen_random_uuid(), 'Ana', 'ana@teste.dev', 'x', 'CIDADAO', now());
                    INSERT INTO regiao VALUES (gen_random_uuid(), 'Centro', 'SP'), (gen_random_uuid(), '=1+1', 'RJ');
                    """);
            // 1h da manhã de 1º de dezembro em UTC ainda é novembro em São Paulo.
            ocorrencia("CRITICA", "ABERTA", "2026-12-01T01:00:00Z");
            ocorrencia("BAIXA", "RESOLVIDA", "2026-11-10T12:00:00Z");
            ocorrencia("BAIXA", "EM_ANALISE", "2026-12-01T03:00:00Z");
            s.execute("""
                    INSERT INTO alerta SELECT gen_random_uuid(), 'OCORRENCIA_CRITICA', id, id, 'x',
                    '2026-11-20T00:00:00Z' FROM regiao WHERE nome = 'Centro'
                    """);
        }
    }

    @AfterAll
    static void fechar() throws SQLException {
        banco.close();
        postgres.stop();
    }

    @Test
    void relatorioSeparaOMesNoFusoDeSaoPaulo() throws SQLException {
        assertEquals("""
                uf,regiao,ocorrencias,criticas,em_aberto,resolvidas,descartadas,alertas
                RJ,"'=1+1",0,0,0,0,0,0
                SP,"Centro",2,1,1,1,0,1
                """, RelatorioHandler.gerar(banco, YearMonth.of(2026, 11)));
    }

    @Test
    void statusContaSoAsAbertas() throws SQLException {
        assertEquals("[{\"uf\":\"RJ\",\"regiao\":\"=1+1\",\"abertas\":0},"
                        + "{\"uf\":\"SP\",\"regiao\":\"Centro\",\"abertas\":2}]",
                StatusHandler.consultar(banco).replaceAll("\\s", ""));
    }

    private static void ocorrencia(String severidade, String status, String criadaEm) throws SQLException {
        try (var s = banco.prepareStatement("""
                INSERT INTO ocorrencia SELECT gen_random_uuid(), r.id, u.id, 'NIVEL_RIO', ?, ?, 'x',
                ?::timestamptz, ?::timestamptz, 0 FROM regiao r, usuario u WHERE r.nome = 'Centro'
                """)) {
            s.setString(1, severidade);
            s.setString(2, status);
            s.setString(3, criadaEm);
            s.setString(4, criadaEm);
            s.executeUpdate();
        }
    }
}
