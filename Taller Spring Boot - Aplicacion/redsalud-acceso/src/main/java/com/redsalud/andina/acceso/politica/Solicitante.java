package com.redsalud.andina.acceso.politica;

import java.util.Objects;

/**
 * ATRIBUTOS DEL SUJETO: quién pide, con qué rol, desde qué centro y de qué red. Los vacíos son {@code ""},
 * nunca {@code null}.
 */
public record Solicitante(String id, Rol rol, String centroId, String redId) {

    public Solicitante {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(rol, "rol");
        centroId = centroId == null ? "" : centroId.trim();
        redId = redId == null ? "" : redId.trim();
    }
}
