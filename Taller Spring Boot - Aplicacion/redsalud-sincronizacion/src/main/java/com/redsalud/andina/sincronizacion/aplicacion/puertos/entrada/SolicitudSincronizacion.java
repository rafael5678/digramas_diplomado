package com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Comando con los datos TAL COMO LLEGAN del centro, todavía sin validar. El validador lo convierte en un
 * {@code LoteSincronizacion} del dominio o en una lista de motivos de rechazo.
 */
public record SolicitudSincronizacion(String llave, String centroId, String actorId, List<CambioSolicitado> cambios) {

    public SolicitudSincronizacion {
        // Sin cuerpo = lista vacía (nunca null). Se admite algún elemento null para poder reportarlo.
        cambios = cambios == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(cambios));
    }

    /** Un cambio sin validar. {@code versionBase} es {@code Long} para distinguir "no vino" de 0. */
    public record CambioSolicitado(String agregadoId, String tipoRecurso, String campo, String valor,
                                   Long versionBase, Instant selladoEn) {
    }
}
