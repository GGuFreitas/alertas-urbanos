package br.com.alertas.funcoes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import java.io.IOException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/** Disparada pelo S3 a cada foto enviada. Grava a miniatura em outro bucket, com a mesma chave. */
public class MiniaturaHandler implements RequestHandler<S3Event, Void> {

    private final S3Client s3 = Ambiente.s3();
    private final String destino = Ambiente.obrigatoria("BUCKET_MINIATURAS");

    @Override
    public Void handleRequest(S3Event evento, Context contexto) {
        for (var registro : evento.getRecords()) {
            String origem = registro.getS3().getBucket().getName();
            String chave = registro.getS3().getObject().getUrlDecodedKey();
            exigirBucketsDiferentes(origem, destino);

            byte[] foto = s3.getObjectAsBytes(g -> g.bucket(origem).key(chave)).asByteArray();
            byte[] miniatura;
            try {
                miniatura = Miniatura.gerar(foto);
            } catch (IOException | RuntimeException e) {
                // Repetir não conserta um arquivo inválido. Registra e segue; a foto fica sem miniatura.
                contexto.getLogger().log("Sem miniatura para " + chave + ": " + e);
                continue;
            }
            s3.putObject(p -> p.bucket(destino).key(chave).contentType("image/jpeg"),
                    RequestBody.fromBytes(miniatura));
        }
        return null;
    }

    /** No mesmo bucket, cada miniatura dispararia a função de novo, sem fim e com custo. */
    static void exigirBucketsDiferentes(String origem, String destino) {
        if (origem.equals(destino)) {
            throw new IllegalStateException("Origem e destino são o mesmo bucket: " + origem);
        }
    }
}
