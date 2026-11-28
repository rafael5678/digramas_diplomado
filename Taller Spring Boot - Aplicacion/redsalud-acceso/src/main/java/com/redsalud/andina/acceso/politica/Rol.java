package com.redsalud.andina.acceso.politica;

import java.util.Arrays;
import java.util.Optional;

/** Los cinco roles de RedSalud Andina. Un rol que no está aquí no existe: se deniega. */
public enum Rol {

    MEDICO_RURAL,
    ESPECIALISTA,
    GESTOR_RED,
    AUDITOR,
    PACIENTE;

    /** Lectura tolerante del texto de la cabecera {@code X-Rol}; vacío si el rol no existe. */
    public static Optional<Rol> desde(String texto) {
        return Optional.ofNullable(texto)
                .flatMap(t -> Arrays.stream(values()).filter(rol -> rol.name().equalsIgnoreCase(t.trim())).findFirst());
    }
}
