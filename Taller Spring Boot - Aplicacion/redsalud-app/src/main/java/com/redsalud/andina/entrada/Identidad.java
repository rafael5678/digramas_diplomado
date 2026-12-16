package com.redsalud.andina.entrada;

import com.redsalud.andina.acceso.application.AccesoService;
import com.redsalud.andina.comun.Actor;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Resuelve la identidad del actor desde el JWT validado (producción / Cognito) cuando existe
 * {@link JwtAuthenticationToken} en el {@link SecurityContextHolder}; en modo local/pruebas sin JWT
 * lee las cabeceras {@code X-Actor}, {@code X-Rol}, {@code X-Centro} y {@code X-Red}.
 */
final class Identidad {

    static final String ACTOR = "X-Actor";
    static final String ROL = "X-Rol";
    static final String CENTRO = "X-Centro";
    static final String RED = "X-Red";

    private Identidad() {
    }

    static Actor de(AccesoService acceso, HttpHeaders cabeceras) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            // Cognito identifica al usuario con un UUID (sub). Para las relaciones
            // clínicas usamos el correo verificado, que es la identidad de dominio
            // estable y real del profesional. Se conserva sub como fallback para
            // tokens de pruebas que no incluyan email.
            String actorId = jwt.getClaimAsString("custom:identidad");
            if (actorId == null || actorId.isBlank()) {
                actorId = jwt.getClaimAsString("email");
            }
            if (actorId == null || actorId.isBlank()) {
                actorId = jwt.getSubject();
            }
            String rol = primerRol(jwt);
            String centro = jwt.getClaimAsString("custom:centro");
            String red = jwt.getClaimAsString("custom:red");
            return acceso.resolver(actorId, rol, centro, red);
        }
        return acceso.resolver(cabeceras.getFirst(ACTOR), cabeceras.getFirst(ROL), cabeceras.getFirst(CENTRO),
                cabeceras.getFirst(RED));
    }

    private static String primerRol(Jwt jwt) {
        String customRol = jwt.getClaimAsString("custom:rol");
        if (customRol != null && !customRol.isBlank()) {
            return customRol;
        }
        List<String> grupos = jwt.getClaimAsStringList("cognito:groups");
        if (grupos != null && !grupos.isEmpty()) {
            return grupos.getFirst();
        }
        return null;
    }
}
