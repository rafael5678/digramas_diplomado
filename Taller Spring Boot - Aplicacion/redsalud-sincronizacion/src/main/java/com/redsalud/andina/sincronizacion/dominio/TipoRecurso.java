package com.redsalud.andina.sincronizacion.dominio;

import java.util.Arrays;
import java.util.Optional;

/**
 * Qué clase de dato clínico cambia. Decide la política de conflicto (tabla de resolución de la Sesión 3).
 */
public enum TipoRecurso {

    NOTA_CLINICA,
    SIGNOS_VITALES,
    CUPO,
    RECETA_FIRMADA;

    /**
     * Crítico = exige consistencia fuerte: un cupo no puede quedar reservado dos veces ni una receta
     * firmada modificarse sobre una versión vieja.
     */
    public boolean esCritico() {
        return switch (this) {
            case CUPO, RECETA_FIRMADA -> true;
            case NOTA_CLINICA, SIGNOS_VITALES -> false;
        };
    }

    /** Lectura tolerante desde el texto del cliente: {@code Optional.empty()} si no existe. */
    public static Optional<TipoRecurso> desde(String nombre) {
        return Optional.ofNullable(nombre)
                .flatMap(texto -> Arrays.stream(values()).filter(tipo -> tipo.name().equalsIgnoreCase(texto)).findFirst());
    }
}
