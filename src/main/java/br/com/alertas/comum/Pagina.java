package br.com.alertas.comum;

import java.util.List;
import org.springframework.data.domain.Page;

/** Formato de página próprio, para o JSON da API não depender das classes do Spring Data. */
public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total) {

    public static <T> Pagina<T> de(Page<T> p) {
        return new Pagina<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements());
    }
}
