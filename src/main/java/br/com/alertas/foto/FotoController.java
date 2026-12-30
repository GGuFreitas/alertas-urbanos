package br.com.alertas.foto;

import br.com.alertas.auth.Papel;
import br.com.alertas.comum.Arquivos;
import br.com.alertas.comum.ConflitoException;
import br.com.alertas.ocorrencia.OcorrenciaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ocorrencias/{ocorrenciaId}/fotos")
public class FotoController {

    private static final int MAXIMO_POR_OCORRENCIA = 10;

    record FotoRequest(
            @NotNull @Pattern(regexp = "image/(jpeg|png)", message = "use image/jpeg ou image/png") String tipo,
            @Positive @Max(10 * 1024 * 1024) long tamanho) {
    }

    /** O cliente faz um PUT em {@code url} com estes cabeçalhos e o arquivo no corpo. */
    record EnvioResponse(UUID id, String url, Map<String, String> cabecalhos, Instant expiraEm) {
    }

    /** {@code url} é nula até o envio terminar, e {@code miniaturaUrl}, até a Lambda gerar a miniatura. */
    record FotoResponse(UUID id, String url, String miniaturaUrl, Instant criadaEm) {
    }

    private final FotoRepository fotos;
    private final OcorrenciaService ocorrencias;
    private final Arquivos arquivos;
    private final String bucketFotos;
    private final String bucketMiniaturas;

    FotoController(FotoRepository fotos, OcorrenciaService ocorrencias, Arquivos arquivos,
            @Value("${app.arquivos.fotos}") String bucketFotos,
            @Value("${app.arquivos.miniaturas}") String bucketMiniaturas) {
        this.fotos = fotos;
        this.ocorrencias = ocorrencias;
        this.arquivos = arquivos;
        this.bucketFotos = bucketFotos;
        this.bucketMiniaturas = bucketMiniaturas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EnvioResponse pedirEnvio(@PathVariable UUID ocorrenciaId, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody FotoRequest req) {
        UUID usuarioId = UUID.fromString(jwt.getSubject());
        boolean operador = Papel.OPERADOR.name().equals(jwt.getClaimAsString("papel"));
        if (!ocorrencias.buscar(ocorrenciaId).getAutorId().equals(usuarioId) && !operador) {
            throw new AccessDeniedException("Só quem registrou a ocorrência ou um operador envia fotos");
        }
        if (fotos.countByOcorrenciaId(ocorrenciaId) >= MAXIMO_POR_OCORRENCIA) {
            throw new ConflitoException("Limite de " + MAXIMO_POR_OCORRENCIA + " fotos por ocorrência");
        }
        Foto foto = fotos.save(new Foto(ocorrenciaId, usuarioId));
        return new EnvioResponse(foto.getId(),
                arquivos.urlDeEnvio(bucketFotos, foto.chave(), req.tipo(), req.tamanho()),
                Map.of("Content-Type", req.tipo()), Instant.now().plus(Arquivos.VALIDADE));
    }

    @GetMapping
    List<FotoResponse> listar(@PathVariable UUID ocorrenciaId) {
        ocorrencias.buscar(ocorrenciaId);
        // Uma listagem por bucket, em vez de uma consulta ao S3 por foto.
        Set<String> enviadas = arquivos.chaves(bucketFotos, Foto.prefixo(ocorrenciaId));
        Set<String> miniaturas = arquivos.chaves(bucketMiniaturas, Foto.prefixo(ocorrenciaId));
        return fotos.findByOcorrenciaIdOrderByCriadaEm(ocorrenciaId).stream()
                .map(f -> new FotoResponse(f.getId(), url(bucketFotos, f, enviadas),
                        url(bucketMiniaturas, f, miniaturas), f.getCriadaEm()))
                .toList();
    }

    private String url(String bucket, Foto foto, Set<String> existentes) {
        return existentes.contains(foto.chave()) ? arquivos.urlDeLeitura(bucket, foto.chave()) : null;
    }
}
