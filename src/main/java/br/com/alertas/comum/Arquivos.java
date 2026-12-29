package br.com.alertas.comum;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Acesso ao S3. O conteúdo nunca passa pela API: o cliente envia e baixa por URL pré-assinada. */
@Component
public class Arquivos {

    public static final Duration VALIDADE = Duration.ofMinutes(10);

    private final S3Client s3;
    private final S3Presigner assinador;

    public Arquivos(S3Client s3, S3Presigner assinador) {
        this.s3 = s3;
        this.assinador = assinador;
    }

    /** Tipo e tamanho entram na assinatura: o S3 recusa um envio diferente do combinado. */
    public String urlDeEnvio(String bucket, String chave, String tipo, long tamanho) {
        return assinador.presignPutObject(a -> a.signatureDuration(VALIDADE)
                .putObjectRequest(p -> p.bucket(bucket).key(chave).contentType(tipo).contentLength(tamanho)))
                .url().toString();
    }

    public String urlDeLeitura(String bucket, String chave) {
        return assinador.presignGetObject(a -> a.signatureDuration(VALIDADE)
                .getObjectRequest(g -> g.bucket(bucket).key(chave)))
                .url().toString();
    }

    public Set<String> chaves(String bucket, String prefixo) {
        return s3.listObjectsV2(l -> l.bucket(bucket).prefix(prefixo)).contents().stream()
                .map(S3Object::key).collect(Collectors.toSet());
    }
}
