package br.com.alertas.relatorio;

import br.com.alertas.comum.Arquivos;
import br.com.alertas.comum.NaoEncontradoException;
import java.time.Instant;
import java.time.YearMonth;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Quem gera o CSV é uma Lambda agendada (funcoes/). Aqui só sai o link. */
@RestController
@RequestMapping("/api/relatorios")
public class RelatorioController {

    record RelatorioResponse(YearMonth mes, String url, Instant expiraEm) {
    }

    private final Arquivos arquivos;
    private final String bucket;

    RelatorioController(Arquivos arquivos, @Value("${app.arquivos.relatorios}") String bucket) {
        this.arquivos = arquivos;
        this.bucket = bucket;
    }

    /** {@code mes} no formato 2026-11. */
    @GetMapping("/{mes}")
    RelatorioResponse buscar(@PathVariable YearMonth mes) {
        String chave = "ocorrencias-" + mes + ".csv";
        if (!arquivos.chaves(bucket, chave).contains(chave)) {
            throw new NaoEncontradoException("Não há relatório de " + mes);
        }
        return new RelatorioResponse(mes, arquivos.urlDeLeitura(bucket, chave),
                Instant.now().plus(Arquivos.VALIDADE));
    }
}
