package com.redsalud.andina.entrada;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint integrado de autenticación local (/auth/login y /auth/jwks.json) para emitir tokens JWT RS256
 * reales a partir de usuario y contraseña sin depender de un servidor externo en desarrollo/demo.
 */
@RestController
@RequestMapping("/auth")
public class AuthApi {

    private record UsuarioDemo(String username, String passwordHash, String rol, String centro, String red) {}

    public record LoginRequest(String username, String password) {}

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, UsuarioDemo> usuarios;
    private final RSAKey rsaKey;

    public AuthApi() throws Exception {
        String hash = encoder.encode("RedSalud2026!");
        this.usuarios = Map.of(
                "medico-centro-3", new UsuarioDemo("medico-centro-3", hash, "MEDICO_RURAL", "centro-3", "red-andina"),
                "esp-1", new UsuarioDemo("esp-1", hash, "ESPECIALISTA", "centro-3", "red-andina"),
                "gestor-1", new UsuarioDemo("gestor-1", hash, "GESTOR_RED", "", "red-andina"),
                "auditor-1", new UsuarioDemo("auditor-1", hash, "AUDITOR", "", "red-andina"),
                "pac-1", new UsuarioDemo("pac-1", hash, "PACIENTE", "centro-3", "red-andina")
        );
        this.rsaKey = new RSAKeyGenerator(2048).keyID("redsalud-app-key-1").generate();
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody(required = false) LoginRequest req) throws Exception {
        // Se valida explícitamente el cuerpo para devolver un 401 claro al cliente
        // en lugar de delegar el error a la deserialización de Spring.
        if (req == null || req.username() == null || req.password() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "usuario y contraseña requeridos"));
        }
        UsuarioDemo u = usuarios.get(req.username().trim());
        // BCrypt compara la contraseña recibida con el hash; nunca se almacena
        // ni se devuelve la contraseña en texto plano.
        if (u == null || !encoder.matches(req.password(), u.passwordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "credenciales inválidas"));
        }
        String jwt = firmar(u);
        // El token se entrega como Bearer: el cliente lo enviará en
        // Authorization en cada endpoint protegido.
        return ResponseEntity.ok(Map.of(
                "accessToken", jwt,
                "tokenType", "Bearer",
                "sub", u.username(),
                "rol", u.rol(),
                "centro", u.centro(),
                "red", u.red()
        ));
    }

    @GetMapping("/jwks.json")
    public Map<String, Object> jwks() {
        return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
    }

    RSAPublicKey publicKey() throws Exception {
        return rsaKey.toRSAPublicKey();
    }

    private String firmar(UsuarioDemo u) throws Exception {
        // Las claims contienen únicamente identidad y atributos necesarios para
        // autorización; la firma RS256 permite verificarlas sin compartir la clave privada.
        Instant ahora = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(u.username())
                .issueTime(Date.from(ahora))
                .expirationTime(Date.from(ahora.plusSeconds(86400)))
                .claim("custom:rol", u.rol())
                .claim("cognito:groups", List.of(u.rol()))
                .claim("custom:centro", u.centro())
                .claim("custom:red", u.red())
                .build();
        SignedJWT signed = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(rsaKey.getKeyID())
                        .type(JOSEObjectType.JWT)
                        .build(),
                claims
        );
        signed.sign(new RSASSASigner(rsaKey));
        return signed.serialize();
    }
}
