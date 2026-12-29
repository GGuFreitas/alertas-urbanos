package br.com.alertas.alerta;

import br.com.alertas.comum.Pagina;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alertas")
public class AlertaController {

    private final AlertaRepository alertas;

    AlertaController(AlertaRepository alertas) {
        this.alertas = alertas;
    }

    @GetMapping
    Pagina<AlertaEvento> listar(
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamanho) {
        var ordem = Sort.by(Sort.Direction.DESC, "criadoEm").and(Sort.by("id"));
        return Pagina.de(alertas.findAll(PageRequest.of(pagina, tamanho, ordem)).map(Alerta::paraEvento));
    }
}
