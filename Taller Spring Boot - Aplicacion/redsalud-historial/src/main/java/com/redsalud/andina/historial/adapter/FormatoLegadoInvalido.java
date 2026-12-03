package com.redsalud.andina.historial.adapter;

/**
 * El texto del legado no viene como "id|resumen". La traducción lo rechaza en vez de dejar pasar un dato
 * mal formado a nuestro modelo: la capa anticorrupción también protege de datos sucios.
 */
public class FormatoLegadoInvalido extends RuntimeException {
    public FormatoLegadoInvalido(String crudo) {
        super("el legado no trae el formato id|resumen: " + crudo);
    }
}
