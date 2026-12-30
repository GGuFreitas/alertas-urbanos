package br.com.alertas.sensor;

import io.awspring.cloud.sqs.operations.SqsTemplate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Só valida e põe na fila, sem tocar no banco: aguenta um pico de leituras. */
@RestController
@RequestMapping("/api/leituras")
public class LeituraController {

    static final String FILA = "leituras";

    /** Com o mesmo {@code id}, repetir o envio não duplica a leitura. */
    record LeituraRequest(
            UUID id,
            @NotBlank @Size(max = 60) String sensor,
            @NotNull @Digits(integer = 9, fraction = 3) BigDecimal valor,
            @NotNull Instant medidaEm) {
    }

    record LeituraAceita(UUID id) {
    }

    private final SqsTemplate sqs;

    LeituraController(SqsTemplate sqs) {
        this.sqs = sqs;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    LeituraAceita receber(@Valid @RequestBody LeituraRequest req) {
        // Uma data no futuro faria o sensor ignorar todas as leituras seguintes. Tolera relógio adiantado.
        if (req.medidaEm().isAfter(Instant.now().plus(Duration.ofMinutes(5)))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "medidaEm está no futuro");
        }
        UUID id = req.id() != null ? req.id() : UUID.randomUUID();
        sqs.send(FILA, new LeituraRecebida(id, req.sensor(), req.valor(), req.medidaEm()));
        return new LeituraAceita(id);
    }
}
