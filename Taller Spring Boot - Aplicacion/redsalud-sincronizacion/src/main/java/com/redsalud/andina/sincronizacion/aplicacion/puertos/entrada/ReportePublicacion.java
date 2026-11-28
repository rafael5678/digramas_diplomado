package com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada;

/**
 * Qué pasó en una pasada del publicador.
 *
 * @param publicados  eventos entregados y marcados
 * @param fallidos    eventos cuyo envío falló; quedan pendientes con un intento más
 * @param postergados eventos que esperan porque falló uno anterior del mismo recurso (orden por agregado)
 */
public record ReportePublicacion(int publicados, int fallidos, int postergados) {

    public int revisados() {
        return publicados + fallidos + postergados;
    }
}
