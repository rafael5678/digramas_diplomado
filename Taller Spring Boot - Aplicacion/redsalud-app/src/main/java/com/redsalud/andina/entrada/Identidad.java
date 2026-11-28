package com.redsalud.andina.entrada;

import com.redsalud.andina.acceso.application.AccesoService;
import com.redsalud.andina.comun.Actor;
import org.springframework.http.HttpHeaders;

/**
 * Lee las cuatro cabeceras de identidad en un solo lugar. Si faltan o el rol no existe, Acceso responde 403
 * y audita el intento (antes, si faltaba una cabecera, Spring respondía 400 sin dejar rastro).
 */
final class Identidad {

    static final String ACTOR = "X-Actor";
    static final String ROL = "X-Rol";
    static final String CENTRO = "X-Centro";
    static final String RED = "X-Red";

    private Identidad() {
    }

    static Actor de(AccesoService acceso, HttpHeaders cabeceras) {
        return acceso.resolver(cabeceras.getFirst(ACTOR), cabeceras.getFirst(ROL), cabeceras.getFirst(CENTRO),
                cabeceras.getFirst(RED));
    }
}
