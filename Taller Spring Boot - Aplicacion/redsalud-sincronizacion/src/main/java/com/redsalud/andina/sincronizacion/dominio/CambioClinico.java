package com.redsalud.andina.sincronizacion.dominio;

import static java.util.Objects.requireNonNull;

import java.time.Instant;

/**
 * Un cambio hecho SIN CONEXIÓN en el centro: el nuevo valor de un campo de un recurso clínico.
 *
 * @param agregadoId  recurso que cambia (episodio, cupo, receta); su id lo genera el centro
 * @param tipo        clase de recurso: decide la política de conflicto
 * @param campo       campo del recurso ("notas", "presion", "estado"...)
 * @param valor       valor nuevo
 * @param versionBase versión del recurso que el centro vio antes de editar (concurrencia optimista)
 * @param selladoEn   instante de la edición según el reloj del centro (ordena las ediciones)
 */
public record CambioClinico(String agregadoId, TipoRecurso tipo, String campo, String valor,
                            long versionBase, Instant selladoEn) {

    private static final String SEPARADOR = "\u001F"; // Carácter de control: no aparece en los datos.

    public CambioClinico {
        Textos.exigir(agregadoId, "agregadoId");
        requireNonNull(tipo, "tipo");
        Textos.exigir(campo, "campo");
        Textos.exigir(valor, "valor");
        requireNonNull(selladoEn, "selladoEn");
        if (versionBase < 0) {
            throw new IllegalArgumentException("versionBase no puede ser negativa");
        }
    }

    /** Clave para detectar el mismo campo repetido dentro de un lote. */
    public String claveDeCampo() {
        return agregadoId + "#" + campo;
    }

    /** Representación estable para la huella: mismo contenido, mismo texto. */
    String canonico() {
        return String.join(SEPARADOR, agregadoId, tipo.name(), campo, valor,
                Long.toString(versionBase), selladoEn.toString());
    }
}
