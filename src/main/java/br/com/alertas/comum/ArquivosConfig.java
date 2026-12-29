package br.com.alertas.comum;

import io.awspring.cloud.autoconfigure.s3.properties.S3Properties;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.providers.AwsRegionProvider;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
class ArquivosConfig {

    /**
     * No Compose, a API fala com o S3 em http://floci:4566, um nome que o navegador não conhece. As URLs
     * pré-assinadas precisam sair com o endereço público. Na AWS, o valor fica vazio.
     */
    @Bean
    S3Presigner s3Presigner(S3Properties props, AwsCredentialsProvider credenciais, AwsRegionProvider regiao,
            @Value("${app.arquivos.endpoint-publico}") String endpointPublico) {
        var builder = S3Presigner.builder()
                .serviceConfiguration(props.toS3Configuration())
                .credentialsProvider(credenciais)
                .region(regiao.getRegion());
        if (!endpointPublico.isBlank()) {
            builder.endpointOverride(URI.create(endpointPublico));
        }
        return builder.build();
    }
}
