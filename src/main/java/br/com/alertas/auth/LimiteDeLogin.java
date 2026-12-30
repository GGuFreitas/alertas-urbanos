package br.com.alertas.auth;

import br.com.alertas.comum.MuitasTentativasException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Freia quem tenta adivinhar senhas. Conta por e-mail e IP juntos, para ninguém trancar a conta de outra pessoa,
 * e também só por IP, para pegar quem testa uma senha comum em muitas contas.
 */
@Component
public class LimiteDeLogin {

    private record Contagem(int tentativas, long segundosRestantes) {
    }

    private final JdbcClient jdbc;
    private final int maximoPorConta;
    private final int maximoPorIp;
    private final Duration janela;

    LimiteDeLogin(JdbcClient jdbc,
            @Value("${app.login.maximo-por-conta}") int maximoPorConta,
            @Value("${app.login.maximo-por-ip}") int maximoPorIp,
            @Value("${app.login.janela}") Duration janela) {
        this.jdbc = jdbc;
        this.maximoPorConta = maximoPorConta;
        this.maximoPorIp = maximoPorIp;
        this.janela = janela;
    }

    /** Conta antes de conferir a senha: contar depois deixaria passar uma rajada simultânea. */
    void registrarTentativa(String email, String ip) {
        exigir(somar(chaveDoIp(ip)), maximoPorIp);
        exigir(somar(chaveDaConta(email, ip)), maximoPorConta);
    }

    /** Senha certa não conta como tentativa: um IP compartilhado por muita gente não é punido por isso. */
    void registrarAcerto(String email, String ip) {
        jdbc.sql("DELETE FROM tentativa_login WHERE chave = ?").param(chaveDaConta(email, ip)).update();
        jdbc.sql("UPDATE tentativa_login SET tentativas = greatest(tentativas - 1, 0) WHERE chave = ?")
                .param(chaveDoIp(ip)).update();
    }

    int apagarVencidas() {
        return jdbc.sql("DELETE FROM tentativa_login WHERE inicio < now() - make_interval(secs => ?)")
                .param(janela.toSeconds()).update();
    }

    /** Um comando só, atômico no banco. A janela conta da primeira tentativa: insistir não a prolonga. */
    private Contagem somar(String chave) {
        return jdbc.sql("""
                INSERT INTO tentativa_login AS t (chave, tentativas, inicio) VALUES (:chave, 1, now())
                ON CONFLICT (chave) DO UPDATE SET
                    tentativas = CASE WHEN t.inicio <= now() - make_interval(secs => :janela)
                                      THEN 1 ELSE t.tentativas + 1 END,
                    inicio = CASE WHEN t.inicio <= now() - make_interval(secs => :janela)
                                  THEN now() ELSE t.inicio END
                RETURNING tentativas,
                          ceil(extract(epoch FROM inicio - now()) + :janela)::bigint AS segundos_restantes
                """)
                .param("chave", chave)
                .param("janela", janela.toSeconds())
                .query((linha, n) -> new Contagem(linha.getInt(1), linha.getLong(2)))
                .single();
    }

    private static void exigir(Contagem contagem, int maximo) {
        if (contagem.tentativas() > maximo) {
            throw new MuitasTentativasException(Duration.ofSeconds(Math.max(1, contagem.segundosRestantes())));
        }
    }

    private static String chaveDoIp(String ip) {
        return SessaoService.hash("ip|" + rede(ip));
    }

    private static String chaveDaConta(String email, String ip) {
        return SessaoService.hash("conta|" + rede(ip) + "|" + email);
    }

    /** Em IPv6, uma pessoa só recebe um bloco /64 inteiro: trocar de endereço dentro dele não zera a conta. */
    static String rede(String ip) {
        if (!ip.contains(":")) {
            return ip;
        }
        try {
            byte[] endereco = InetAddress.getByName(ip).getAddress(); // com ":", nunca consulta o DNS
            return endereco.length == 16 ? HexFormat.of().formatHex(Arrays.copyOf(endereco, 8)) : ip;
        } catch (UnknownHostException e) {
            return ip;
        }
    }
}
