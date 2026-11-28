package com.redsalud.andina.sincronizacion.dominio;

import java.time.Instant;

/**
 * EVENTOS DE DOMINIO · Hechos que ya ocurrieron y que otros módulos necesitan saber.
 *
 * <p>Todos tienen contenido obligatorio: no existe un evento "vacío". Se guardan en la bandeja de salida
 * (outbox) en la misma transacción que el cambio y se publican después.</p>
 */
public sealed interface EventoClinico {

    /** Id único: el consumidor lo usa para descartar entregas repetidas. */
    String eventoId();

    /** Recurso al que pertenece: define el orden de publicación. */
    String agregadoId();

    Instant ocurridoEn();

    /** Un valor entró en el recurso. */
    record CambioAplicado(String eventoId, String agregadoId, TipoRecurso tipo, String campo, String valor,
                          long version, String centroId, String actorId, Instant ocurridoEn) implements EventoClinico {
    }

    /** Dos valores distintos del mismo campo: se guardan los dos (resolver sin borrar información). */
    record ConflictoResuelto(String eventoId, String agregadoId, String campo, String valorVigente,
                             String valorEntrante, String valorGanador, String actorId, Instant ocurridoEn)
            implements EventoClinico {
    }

    /** Un cambio no se aplicó; queda constancia de quién lo intentó y sobre qué versión. */
    record CambioRechazado(String eventoId, String agregadoId, TipoRecurso tipo, String campo, MotivoRechazo motivo,
                           long versionBase, long versionActual, String actorId, Instant ocurridoEn)
            implements EventoClinico {
    }
}
