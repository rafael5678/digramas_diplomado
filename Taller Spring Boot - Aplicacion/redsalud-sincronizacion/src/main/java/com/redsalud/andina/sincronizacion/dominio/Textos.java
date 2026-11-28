package com.redsalud.andina.sincronizacion.dominio;

/** Ayuda de invariantes para los constructores del dominio. */
final class Textos {

    private Textos() {
    }

    static String exigir(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " es obligatorio");
        }
        return valor;
    }
}
