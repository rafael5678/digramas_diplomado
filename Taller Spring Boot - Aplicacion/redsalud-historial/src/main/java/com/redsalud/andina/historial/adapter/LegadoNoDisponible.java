package com.redsalud.andina.historial.adapter;

/** El legado no respondió: caído, lento (más de 2 s) o con el circuito abierto. */
public class LegadoNoDisponible extends RuntimeException {
    public LegadoNoDisponible() {
        super("el legado no respondió");
    }
}
