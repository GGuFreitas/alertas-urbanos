package br.com.alertas.funcoes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** Entra sem senha em um RDS do Floci, que confere a assinatura do token como a AWS faz. */
class BancoIamIT {

    private static final GenericContainer<?> floci = new GenericContainer<>("floci/floci:2.7.0-compat")
            .withExposedPorts(4566, 7001)
            .withEnv("FLOCI_STORAGE_MODE", "memory")
            .withEnv("FLOCI_SERVICES_RDS_ENDPOINT_HOST", "localhost")
            .withFileSystemBind("/var/run/docker.sock", "/var/run/docker.sock", BindMode.READ_WRITE)
            .waitingFor(Wait.forHealthcheck());
    private static String url;

    @BeforeAll
    static void criarBanco() throws Exception {
        System.setProperty("aws.region", "us-east-1");
        System.setProperty("aws.accessKeyId", "test");
        System.setProperty("aws.secretAccessKey", "test");
        floci.start();
        aws("rds", "create-db-instance", "--db-instance-identifier", "alertas", "--engine", "postgres",
                "--db-instance-class", "db.t3.micro", "--allocated-storage", "20", "--db-name", "alertas",
                "--master-username", "dono", "--master-user-password", "senha-do-dono", "--port", "7001",
                "--enable-iam-database-authentication");
        aws("rds", "wait", "db-instance-available", "--db-instance-identifier", "alertas");
        url = "jdbc:postgresql://" + aws("rds", "describe-db-instances", "--output", "text", "--query",
                "DBInstances[0].join(':', [Endpoint.Address, to_string(Endpoint.Port)])") + "/alertas";

        try (Connection dono = DriverManager.getConnection(url, "dono", "senha-do-dono");
                var s = dono.createStatement()) {
            File[] migrations = new File("../src/main/resources/db/migration").listFiles();
            Arrays.sort(migrations);
            for (File migration : migrations) {
                s.execute(Files.readString(migration.toPath()));
            }
            s.execute(Files.readString(Path.of("../infra/banco/usuario-funcoes.sql")));
        }
    }

    /** O Floci cria o PostgreSQL em outro container, que o Testcontainers não conhece. */
    @AfterAll
    static void apagarBanco() throws Exception {
        try {
            aws("rds", "delete-db-instance", "--db-instance-identifier", "alertas", "--skip-final-snapshot");
        } finally {
            floci.stop();
        }
    }

    @Test
    void asFuncoesRodamSemSenha() throws SQLException {
        try (Connection banco = entrar("alertas_funcoes", null)) {
            assertEquals("[]", StatusHandler.consultar(banco));
            assertTrue(RelatorioHandler.gerar(banco, YearMonth.of(2026, 11)).startsWith("uf,regiao"));
        }
    }

    @Test
    void naoLeDadoPessoalNemGrava() throws SQLException {
        try (Connection banco = entrar("alertas_funcoes", null); var s = banco.createStatement()) {
            for (String proibido : new String[] {"SELECT email FROM usuario", "SELECT * FROM refresh_token",
                    "SELECT descricao FROM ocorrencia", "DELETE FROM regiao"}) {
                SQLException e = assertThrows(SQLException.class, () -> s.execute(proibido), proibido);
                assertEquals("42501", e.getSQLState()); // permissão negada
            }
        }
    }

    @Test
    void recusaSenhaNoLugarDoToken() {
        assertThrows(SQLException.class, () -> entrar("alertas_funcoes", "qualquer").close());
    }

    private static Connection entrar(String usuario, String senha) throws SQLException {
        return Ambiente.banco(senha == null
                ? Map.of("DB_URL", url, "DB_USER", usuario)
                : Map.of("DB_URL", url, "DB_USER", usuario, "DB_PASSWORD", senha));
    }

    private static String aws(String... argumentos) throws IOException, InterruptedException {
        String[] comando = new String[argumentos.length + 1];
        comando[0] = "aws";
        System.arraycopy(argumentos, 0, comando, 1, argumentos.length);
        var r = floci.execInContainer(comando);
        assertEquals(0, r.getExitCode(), r.getStderr());
        return r.getStdout().trim();
    }
}
