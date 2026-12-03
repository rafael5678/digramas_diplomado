package com.redsalud.andina.entrada;

import com.redsalud.andina.seguridad.JwtService;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthApi {
    private final JwtService jwt;
    public AuthApi(JwtService jwt) { this.jwt = jwt; }

    @PostMapping("/token")
    public Map<String, String> token(@RequestBody TokenRequest request) {
        if (request.actor() == null || request.actor().isBlank() || request.rol() == null || request.rol().isBlank()) {
            throw new IllegalArgumentException("actor y rol son obligatorios");
        }
        return Map.of("access_token", jwt.emitir(request.actor(), request.rol(), request.centro()),
                "token_type", "Bearer");
    }

    public record TokenRequest(String actor, String rol, String centro) {}
}
