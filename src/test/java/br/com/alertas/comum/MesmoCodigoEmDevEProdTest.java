package br.com.alertas.comum;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.awspring.cloud.autoconfigure.core.AwsAutoConfiguration;
import io.awspring.cloud.autoconfigure.core.CredentialsProviderAutoConfiguration;
import io.awspring.cloud.autoconfigure.core.RegionProviderAutoConfiguration;
import io.awspring.cloud.autoconfigure.s3.S3AutoConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Floci e AWS usam as mesmas classes. O que muda são os arquivos de config/. */
class MesmoCodigoEmDevEProdTest {

    private static final Path DEV = Path.of("config/dev.env");
    private static final Path PROD = Path.of("config/prod.env.exemplo");

    @Test
    void devAssinaUrlDoFloci() throws IOException {
        assertEquals("http://localhost:4566/alertas-fotos-000000000000/foto", urlAssinadaCom(DEV));
    }

    @Test
    void prodAssinaUrlDaAws() throws IOException {
        assertEquals("https://alertas-fotos-123456789012.s3.amazonaws.com/foto", urlAssinadaCom(PROD));
    }

    @Test
    void osDoisArquivosTemAsMesmasVariaveis() throws IOException {
        assertEquals(nomes(DEV), nomes(PROD));
    }

    private static String urlAssinadaCom(Path arquivo) throws IOException {
        String[] variaveis = Files.readAllLines(arquivo).stream()
                .filter(l -> l.matches("[A-Z].*"))
                .map(l -> l.replace("<conta>", "123456789012"))
                .toArray(String[]::new);
        var url = new String[1];
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(AwsAutoConfiguration.class, S3AutoConfiguration.class,
                        CredentialsProviderAutoConfiguration.class, RegionProviderAutoConfiguration.class))
                .withUserConfiguration(ArquivosConfig.class, Arquivos.class)
                .withPropertyValues(variaveis)
                .withPropertyValues("spring.cloud.aws.region.static=us-east-1",
                        "spring.cloud.aws.credentials.access-key=x", "spring.cloud.aws.credentials.secret-key=x")
                .run(ctx -> url[0] = ctx.getBean(Arquivos.class).urlDeLeitura(
                        ctx.getEnvironment().getProperty("app.arquivos.fotos"), "foto"));
        return url[0].substring(0, url[0].indexOf('?'));
    }

    /** Inclui as que prod cita em comentário para deixar de fora. */
    private static Set<String> nomes(Path arquivo) throws IOException {
        return Pattern.compile("(?m)^(?:# )?([A-Z][A-Z0-9_]+)=").matcher(Files.readString(arquivo)).results()
                .map(r -> r.group(1)).collect(Collectors.toSet());
    }
}
