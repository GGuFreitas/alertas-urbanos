package br.com.alertas.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    // O BCrypt considera no máximo 72 bytes da senha.
    record RegistroRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Email @Size(max = 180) String email,
            @NotBlank @Size(min = 8, max = 72) String senha) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank String senha) {
    }

    record UsuarioResponse(UUID id, String nome, String email, Papel papel) {
    }

    record RefreshRequest(@NotBlank @Size(max = 100) String refreshToken) {
    }

    private final AuthService service;
    private final SessaoService sessoes;

    public AuthController(AuthService service, SessaoService sessoes) {
        this.service = service;
        this.sessoes = sessoes;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    UsuarioResponse registrar(@Valid @RequestBody RegistroRequest req) {
        // @Size conta letras, e "ã" ocupa 2 bytes: sem isto, o BCrypt lança erro e a resposta seria 500.
        if (req.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A senha passa de 72 bytes");
        }
        // O papel nunca vem do cliente: quem se cadastra é sempre CIDADAO.
        Usuario u = service.registrar(req.nome(), req.email(), req.senha(), Papel.CIDADAO);
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), u.getPapel());
    }

    @PostMapping("/login")
    AuthService.Tokens login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return service.login(req.email(), req.senha(), http.getRemoteAddr());
    }

    /** O refresh token enviado deixa de valer: guarde o que voltar. */
    @PostMapping("/renovar")
    AuthService.Tokens renovar(@Valid @RequestBody RefreshRequest req) {
        return service.renovar(req.refreshToken());
    }

    /** O token de acesso já emitido ainda vale até expirar, no máximo 15 minutos. */
    @PostMapping("/sair")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sair(@Valid @RequestBody RefreshRequest req) {
        sessoes.encerrar(req.refreshToken());
    }
}
