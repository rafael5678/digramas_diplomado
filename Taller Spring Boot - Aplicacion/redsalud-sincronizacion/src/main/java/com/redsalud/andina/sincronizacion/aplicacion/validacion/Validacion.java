package com.redsalud.andina.sincronizacion.aplicacion.validacion;

import java.util.List;
import java.util.function.Function;

/**
 * Resultado de validar: o un valor válido, o TODOS los motivos por los que no lo es (no solo el primero).
 * Es un tipo suma ({@code sealed}) que se consume con {@link #plegar}, sin {@code if}/{@code null}.
 */
public sealed interface Validacion<T> {

    <R> R plegar(Function<T, R> siEsValida, Function<List<String>, R> siEsInvalida);

    record Valida<T>(T valor) implements Validacion<T> {
        public <R> R plegar(Function<T, R> siEsValida, Function<List<String>, R> siEsInvalida) {
            return siEsValida.apply(valor);
        }
    }

    record Invalida<T>(List<String> motivos) implements Validacion<T> {
        public Invalida {
            motivos = List.copyOf(motivos);
        }

        public <R> R plegar(Function<T, R> siEsValida, Function<List<String>, R> siEsInvalida) {
            return siEsInvalida.apply(motivos);
        }
    }
}
