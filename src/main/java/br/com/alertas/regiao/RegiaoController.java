package br.com.alertas.regiao;

import br.com.alertas.comum.ConflitoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Cadastro simples, sem regra de negócio: o controller fala direto com o repositório. */
@RestController
@RequestMapping("/api/regioes")
public class RegiaoController {

    record RegiaoRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotNull @Pattern(regexp = "[A-Z]{2}", message = "use a sigla com 2 letras maiúsculas") String uf) {
    }

    record RegiaoResponse(UUID id, String nome, String uf) {
        static RegiaoResponse de(Regiao r) {
            return new RegiaoResponse(r.getId(), r.getNome(), r.getUf());
        }
    }

    private final RegiaoRepository regioes;

    public RegiaoController(RegiaoRepository regioes) {
        this.regioes = regioes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    RegiaoResponse criar(@Valid @RequestBody RegiaoRequest req) {
        String nome = req.nome().trim();
        if (regioes.existsByNomeIgnoreCaseAndUf(nome, req.uf())) {
            throw new ConflitoException("Região já cadastrada");
        }
        return RegiaoResponse.de(regioes.save(new Regiao(nome, req.uf())));
    }

    @GetMapping
    List<RegiaoResponse> listar() {
        return regioes.findAll(Sort.by("uf", "nome")).stream().map(RegiaoResponse::de).toList();
    }
}
