package br.com.alertas.auth;

import br.com.alertas.comum.ConflitoException;
import br.com.alertas.comum.CredenciaisInvalidasException;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** {@code token} acompanha cada chamada e dura pouco. {@code refreshToken} só serve para pedir outro. */
    public record Tokens(String token, String refreshToken) {
    }

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final JwtProperties props;
    private final SessaoService sessoes;
    private final LimiteDeLogin limite;
    private final String hashDeNinguem;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, JwtEncoder jwt, JwtProperties props,
            SessaoService sessoes, LimiteDeLogin limite) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.jwt = jwt;
        this.props = props;
        this.sessoes = sessoes;
        this.limite = limite;
        this.hashDeNinguem = encoder.encode("ninguem");
    }

    @Transactional
    public Usuario registrar(String nome, String email, String senha, Papel papel) {
        String normalizado = normalizar(email);
        if (usuarios.existsByEmail(normalizado)) {
            throw new ConflitoException("E-mail já cadastrado");
        }
        return usuarios.save(new Usuario(nome.trim(), normalizado, encoder.encode(senha), papel));
    }

    /** Sem transação: o BCrypt é lento de propósito e seguraria uma conexão do banco à toa. */
    public Tokens login(String email, String senha, String ip) {
        String normalizado = normalizar(email);
        limite.registrarTentativa(normalizado, ip);
        // A mesma resposta, no mesmo tempo, para e-mail inexistente e senha errada: não revela quem tem conta.
        Usuario usuario = usuarios.findByEmail(normalizado).orElse(null);
        boolean confere = encoder.matches(senha, usuario == null ? hashDeNinguem : usuario.getSenhaHash());
        if (usuario == null || !confere) {
            throw new CredenciaisInvalidasException("E-mail ou senha inválidos");
        }
        limite.registrarAcerto(normalizado, ip);
        return new Tokens(acesso(usuario), sessoes.abrir(usuario.getId()));
    }

    /** Lê o usuário de novo: uma mudança de papel passa a valer aqui. */
    public Tokens renovar(String refreshToken) {
        var renovacao = sessoes.renovar(refreshToken);
        return new Tokens(acesso(usuarios.findById(renovacao.usuarioId()).orElseThrow()), renovacao.refreshToken());
    }

    private String acesso(Usuario usuario) {
        Instant agora = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer("alertas-api")
                .subject(usuario.getId().toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(props.validade()))
                .claim("papel", usuario.getPapel().name())
                .build();
        var cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwt.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
