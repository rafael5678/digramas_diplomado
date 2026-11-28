package com.redsalud.andina.sincronizacion.dominio;

import static java.util.Objects.requireNonNull;

import java.util.List;

/**
 * Lo que un centro envía al reconectarse: uno o más cambios bajo una llave de idempotencia.
 *
 * <p>Invariante central: <b>un lote nunca está vacío</b>. Si no hay cambios no hay nada que sincronizar, y
 * por lo tanto tampoco llave que guardar ni eventos que publicar.</p>
 */
public record LoteSincronizacion(LlaveIdempotencia llave, String centroId, String actorId,
                                 List<CambioClinico> cambios) {

    public static final int MAXIMO_CAMBIOS = 100;

    public LoteSincronizacion {
        requireNonNull(llave, "llave");
        Textos.exigir(centroId, "centroId");
        Textos.exigir(actorId, "actorId");
        cambios = List.copyOf(cambios); // Copia inmutable: nadie puede alterar el lote después.
        if (cambios.isEmpty() || cambios.size() > MAXIMO_CAMBIOS) {
            throw new IllegalArgumentException("un lote trae entre 1 y " + MAXIMO_CAMBIOS + " cambios");
        }
    }

    public Huella huella() {
        return Huella.de(this);
    }
}
