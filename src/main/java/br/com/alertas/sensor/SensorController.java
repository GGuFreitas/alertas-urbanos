package br.com.alertas.sensor;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sensores")
public class SensorController {

    record SensorRequest(
            @NotBlank @Size(max = 60) String codigo,
            @NotNull UUID regiaoId,
            @NotNull TipoSensor tipo,
            @NotNull @Digits(integer = 9, fraction = 3) BigDecimal limiteAlerta) {
    }

    record SensorResponse(UUID id, String codigo, UUID regiaoId, TipoSensor tipo, BigDecimal limiteAlerta,
            BigDecimal ultimoValor, Instant ultimaLeituraEm, boolean emAlerta, boolean silencioso) {
        static SensorResponse de(Sensor s) {
            return new SensorResponse(s.getId(), s.getCodigo(), s.getRegiaoId(), s.getTipo(), s.getLimiteAlerta(),
                    s.getUltimoValor(), s.getUltimaLeituraEm(), s.isEmAlerta(), s.isSilencioso());
        }
    }

    private final SensorService service;

    SensorController(SensorService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SensorResponse cadastrar(@Valid @RequestBody SensorRequest req) {
        return SensorResponse.de(
                service.cadastrar(req.codigo(), req.regiaoId(), req.tipo(), req.limiteAlerta()));
    }

    @GetMapping
    List<SensorResponse> listar() {
        return service.listar().stream().map(SensorResponse::de).toList();
    }
}
