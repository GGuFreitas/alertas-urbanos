package br.com.alertas.funcoes;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import java.util.Properties;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;
import software.amazon.awssdk.services.rds.RdsUtilities;
import software.amazon.awssdk.services.s3.S3Client;

/** O que as funções leem das variáveis de ambiente. */
final class Ambiente {

    private static final AwsCredentialsProvider CREDENCIAIS = DefaultCredentialsProvider.builder().build();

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
        return banco(System.getenv());
    }

    /** O ambiente decide só pela variável: com DB_PASSWORD usa a senha, sem ela pede um token ao IAM. */
    static Connection banco(Map<String, String> variaveis) throws SQLException {
        String url = variaveis.get("DB_URL");
        var acesso = new Properties();
        acesso.setProperty("user", variaveis.get("DB_USER"));
        String senha = variaveis.get("DB_PASSWORD");
        if (senha != null && !senha.isBlank()) {
            acesso.setProperty("password", senha);
        } else {
            acesso.setProperty("password", tokenDoIam(url, variaveis.get("DB_USER")));
            acesso.setProperty("sslmode", "require"); // o token não pode passar aberto na rede
        }
        return DriverManager.getConnection(url, acesso);
    }

    /** Assinado com a permissão da própria função, sem chamada de rede. Vale 15 minutos, só para este usuário. */
    private static String tokenDoIam(String url, String usuario) {
        URI endereco = URI.create(url.substring("jdbc:".length()));
        return RdsUtilities.builder()
                .region(DefaultAwsRegionProviderChain.builder().build().getRegion())
                .credentialsProvider(CREDENCIAIS)
                .build()
                .generateAuthenticationToken(t -> t.hostname(endereco.getHost())
                        .port(endereco.getPort() == -1 ? 5432 : endereco.getPort())
                        .username(usuario));
    }
}
