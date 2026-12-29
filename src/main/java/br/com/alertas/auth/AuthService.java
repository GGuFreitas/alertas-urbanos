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

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final JwtProperties props;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, JwtEncoder jwt, JwtProperties props) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.jwt = jwt;
        this.props = props;
    }

    @Transactional
    public Usuario registrar(String nome, String email, String senha, Papel papel) {
        String normalizado = normalizar(email);
        if (usuarios.existsByEmail(normalizado)) {
            throw new ConflitoException("E-mail já cadastrado");
        }
        return usuarios.save(new Usuario(nome.trim(), normalizado, encoder.encode(senha), papel));
    }

    @Transactional(readOnly = true)
    public String login(String email, String senha) {
        // A mesma resposta para e-mail inexistente e senha errada: não revela quem tem conta.
        Usuario usuario = usuarios.findByEmail(normalizar(email))
                .filter(u -> encoder.matches(senha, u.getSenhaHash()))
                .orElseThrow(CredenciaisInvalidasException::new);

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
