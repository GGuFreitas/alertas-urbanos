package br.com.alertas.ocorrencia;

import br.com.alertas.comum.Pagina;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ocorrencias")
public class OcorrenciaController {

    record OcorrenciaRequest(
            @NotNull UUID regiaoId,
            @NotNull TipoOcorrencia tipo,
            @NotNull Severidade severidade,
            @NotBlank @Size(max = 1000) String descricao) {
    }

    record StatusRequest(@NotNull StatusOcorrencia status) {
    }

    record OcorrenciaResponse(UUID id, UUID regiaoId, String regiao, TipoOcorrencia tipo, Severidade severidade,
            StatusOcorrencia status, String descricao, Instant criadaEm, Instant atualizadaEm) {
        static OcorrenciaResponse de(Ocorrencia o) {
            return new OcorrenciaResponse(o.getId(), o.getRegiao().getId(), o.getRegiao().getNome(), o.getTipo(),
                    o.getSeveridade(), o.getStatus(), o.getDescricao(), o.getCriadaEm(), o.getAtualizadaEm());
        }
    }

    private final OcorrenciaService service;

    public OcorrenciaController(OcorrenciaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OcorrenciaResponse registrar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OcorrenciaRequest req) {
        UUID autorId = UUID.fromString(jwt.getSubject());
        return OcorrenciaResponse.de(
                service.registrar(autorId, req.regiaoId(), req.tipo(), req.severidade(), req.descricao()));
    }

    @GetMapping
    Pagina<OcorrenciaResponse> listar(
            @RequestParam(required = false) UUID regiaoId,
            @RequestParam(required = false) StatusOcorrencia status,
            @RequestParam(required = false) Severidade severidade,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamanho) {
        var ordem = Sort.by(Sort.Direction.DESC, "criadaEm").and(Sort.by("id"));
        var resultado = service.listar(regiaoId, status, severidade, PageRequest.of(pagina, tamanho, ordem));
        return Pagina.de(resultado.map(OcorrenciaResponse::de));
    }

    @GetMapping("/{id}")
    OcorrenciaResponse buscar(@PathVariable UUID id) {
        return OcorrenciaResponse.de(service.buscar(id));
    }

    @PatchMapping("/{id}/status")
    OcorrenciaResponse mudarStatus(@PathVariable UUID id, @Valid @RequestBody StatusRequest req) {
        return OcorrenciaResponse.de(service.mudarStatus(id, req.status()));
    }
}
