package br.com.alertas.funcoes;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.s3.S3Client;

/** O que as funções leem das variáveis de ambiente. */
final class Ambiente {

    private Ambiente() {
    }

    static String obrigatoria(String nome) {
        String valor = System.getenv(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta a variável " + nome);
        }
        return valor;
    }

    static S3Client s3() {
        return S3Client.builder()
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                // O Floci só atende com o bucket no caminho. Na AWS, a variável não existe.
                .forcePathStyle(Boolean.parseBoolean(System.getenv("S3_PATH_STYLE")))
                .build();
    }

    static Connection banco() throws SQLException {
        return DriverManager.getConnection(
                obrigatoria("DB_URL"), obrigatoria("DB_USER"), obrigatoria("DB_PASSWORD"));
    }
}
