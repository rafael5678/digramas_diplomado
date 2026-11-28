package com.redsalud.andina.sincronizacion.dominio;

import java.util.regex.Pattern;

/**
 * VALUE OBJECT · Identifica un ENVÍO del centro, no el dato que cambia.
 *
 * <p>La genera el centro y la repite en cada reintento del mismo lote. Si existe un objeto de este tipo,
 * es válido: el constructor rechaza cualquier valor fuera del formato (fail fast).</p>
 */
public record LlaveIdempotencia(String valor) {

    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    public LlaveIdempotencia {
        if (!esValida(valor)) {
            throw new IllegalArgumentException("llave de idempotencia inválida");
        }
    }

    /** Permite validar sin lanzar excepción (lo usa el validador para acumular motivos). */
    public static boolean esValida(String candidata) {
        return candidata != null && FORMATO.matcher(candidata).matches();
    }
}
