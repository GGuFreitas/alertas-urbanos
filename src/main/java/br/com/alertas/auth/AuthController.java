package br.com.alertas.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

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

    record TokenResponse(String token) {
    }

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    UsuarioResponse registrar(@Valid @RequestBody RegistroRequest req) {
        // O papel nunca vem do cliente: quem se cadastra é sempre CIDADAO.
        Usuario u = service.registrar(req.nome(), req.email(), req.senha(), Papel.CIDADAO);
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), u.getPapel());
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return new TokenResponse(service.login(req.email(), req.senha()));
    }
}
