package com.redsalud.andina;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.redsalud.andina.auditoria.application.AuditoriaService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Contract Test real de producción: levanta un endpoint HTTP real (/jwks.json) con llave RSA
 * para que NimbusJwtDecoder descargue la clave pública por HTTP y valide firma RS256, kid, exp y claims
 * sin mockear JwtDecoder.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JwtContratoRealTest {

    private static RSAKey rsaJwk;
    private static HttpServer jwksServer;
    private static String jwksUrl;

    @Autowired
    TestRestTemplate http;

    @Autowired
    AuditoriaService auditoria;

    @DynamicPropertySource
    static void configurarJwksReal(DynamicPropertyRegistry registry) throws Exception {
        rsaJwk = new RSAKeyGenerator(2048).keyID("cognito-key-1").generate();
        String jwksJson = new JWKSet(rsaJwk.toPublicJWK()).toString();

        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwksServer.createContext("/jwks.json", exchange -> {
            byte[] bytes = jwksJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        jwksServer.start();
        jwksUrl = "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/jwks.json";

        registry.add("redsalud.seguridad.modo", () -> "jwt");
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> jwksUrl);
        registry.add("COGNITO_CLIENT_ID", () -> "5tvbbv4riogrihinsb857vl39a");
    }

    @AfterAll
    static void detenerServidorJwks() throws IOException {
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @Test
    void sinTokenResponde401ConWwwAuthenticateYAudita() {
        int antes = auditoria.cantidad();
        ResponseEntity<String> resp = http.getForEntity("/api/historial/p-1", String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resp.getHeaders().getFirst("WWW-Authenticate")).contains("Bearer");
        assertThat(auditoria.cantidad()).isGreaterThan(antes);
    }

    @Test
    void tokenConFirmaInvalidaResponde401() throws Exception {
        RSAKey otraLlave = new RSAKeyGenerator(2048).keyID("cognito-key-1").generate();
        String tokenFalso = firmarJwt(otraLlave, "atacante", "ESPECIALISTA", null, "centro-1", "red-andina", 300);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokenFalso);
        ResponseEntity<String> resp = http.exchange(
                "/api/historial/p-1", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void jwtPacienteConCabecerasFalsificadasEsRechazado403YAudita() throws Exception {
        int antes = auditoria.cantidad();
        String tokenPaciente = firmarJwt(rsaJwk, "pac-77", null, List.of("PACIENTE"), "centro-1", "red-andina", 300);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokenPaciente);
        // Intento de suplantación por cabeceras sin firma: debe ser ignorado en modo JWT
        headers.set("X-Actor", "esp-falso");
        headers.set("X-Rol", "ESPECIALISTA");

        ResponseEntity<String> resp = http.exchange(
                "/api/historial/p-77", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(auditoria.cantidad()).isGreaterThan(antes);
    }

    @Test
    void jwtEspecialistaValidoPorJwksHttpResponde200ConFreshness() throws Exception {
        String tokenMedico = firmarJwt(rsaJwk, "med-c3", "MEDICO_RURAL", null, "centro-3", "red-andina", 300);
        HttpHeaders headersMed = new HttpHeaders();
        headersMed.setBearerAuth(tokenMedico);
        headersMed.set("Content-Type", "application/json");
        ResponseEntity<String> reserva = http.exchange(
                "/api/agenda/cupos/cupo-jwt-1/reservas",
                HttpMethod.POST,
                new HttpEntity<>("{\"pacienteId\":\"p-jwt-1\",\"especialistaId\":\"esp-10\"}", headersMed),
                String.class);
        assertThat(reserva.getStatusCode()).isEqualTo(HttpStatus.OK);

        String tokenEspecialista = firmarJwt(rsaJwk, "esp-10", "ESPECIALISTA", null, "centro-3", "red-andina", 300);
        HttpHeaders headersEsp = new HttpHeaders();
        headersEsp.setBearerAuth(tokenEspecialista);

        ResponseEntity<String> resp = http.exchange(
                "/api/historial/p-jwt-1", HttpMethod.GET, new HttpEntity<>(headersEsp), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getHeaders().getFirst("X-Data-Freshness")).isNotBlank();
    }

    @Test
    void tokenQueNoEsAccessResponde401() throws Exception {
        String token = firmarJwtConClaims(rsaJwk, "esp-10", "ESPECIALISTA", null,
                "centro-3", "red-andina", 300, "id", "5tvbbv4riogrihinsb857vl39a");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<String> resp = http.exchange(
                "/api/historial/p-jwt-1", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void tokenDeOtroClienteResponde401() throws Exception {
        String token = firmarJwtConClaims(rsaJwk, "esp-10", "ESPECIALISTA", null,
                "centro-3", "red-andina", 300, "access", "cliente-no-autorizado");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<String> resp = http.exchange(
                "/api/historial/p-jwt-1", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static String firmarJwt(RSAKey llave, String sub, String customRol, List<String> groups,
                                    String centro, String red, long expSeconds) throws Exception {
        return firmarJwtConClaims(llave, sub, customRol, groups, centro, red, expSeconds,
                "access", "5tvbbv4riogrihinsb857vl39a");
    }

    private static String firmarJwtConClaims(RSAKey llave, String sub, String customRol, List<String> groups,
                                             String centro, String red, long expSeconds,
                                             String tokenUse, String clientId) throws Exception {
        Instant ahora = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .subject(sub)
                .issueTime(Date.from(ahora))
                .expirationTime(Date.from(ahora.plusSeconds(expSeconds)))
                .claim("token_use", tokenUse)
                .claim("client_id", clientId)
                .claim("custom:centro", centro)
                .claim("custom:red", red);
        if (customRol != null) {
            claims.claim("custom:rol", customRol);
        }
        if (groups != null) {
            claims.claim("cognito:groups", groups);
        }

        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(llave.getKeyID())
                        .type(JOSEObjectType.JWT)
                        .build(),
                claims.build()
        );
        signedJwt.sign(new RSASSASigner(llave));
        return signedJwt.serialize();
    }
}
