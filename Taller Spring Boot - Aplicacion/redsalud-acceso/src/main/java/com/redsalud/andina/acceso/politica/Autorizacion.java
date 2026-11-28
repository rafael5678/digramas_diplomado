package com.redsalud.andina.acceso.politica;

/**
 * La respuesta de la política: permitida o denegada CON su motivo. {@code sealed}: no hay un tercer caso, y
 * quien la use está obligado a tratar los dos.
 */
public sealed interface Autorizacion {

    record Permitida() implements Autorizacion {
    }

    /**
     * @param motivo explicación para Auditoría y para la respuesta 403
     * @param regla  regla de la SPEC que negó (por ejemplo {@code AC-RBAC} o {@code AC-03})
     */
    record Denegada(String motivo, String regla) implements Autorizacion {
    }

    static Autorizacion permitida() {
        return new Permitida();
    }

    default boolean esPermitida() {
        return this instanceof Permitida;
    }
}
