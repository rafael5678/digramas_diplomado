package com.redsalud.andina.historial.adapter;

import com.redsalud.andina.historial.persistence.HistorialLectura;
import java.time.Duration;
import java.time.Instant;

/**
 * CAPA ANTICORRUPCIÓN (ACL): traduce el modelo del legado al modelo nuestro.
 *
 * <p>Mapa de traducción (ADR-002): la línea del legado "id|resumen" entra como {@link HistorialLectura}
 * con el resumen y una fecha de vigencia. El id del legado NO cruza: nuestro modelo no se "contamina" con
 * el formato del sistema viejo. Si el legado cambia, solo se toca esta clase.</p>
 */
public final class TraduccionLegado {

    private TraduccionLegado() {
        // Clase de utilidades: no se instancia.
    }

    public static HistorialLectura aCanonico(String pacienteId, String crudo) {
        String[] partes = crudo.split("\\|", 2); // Separa "id|resumen" (máximo 2 partes).
        if (partes.length != 2 || partes[1].isBlank()) {
            throw new FormatoLegadoInvalido(crudo); // Sin resumen: no se acepta.
        }
        // La copia queda vigente 12 horas; después se vuelve a consultar al legado.
        return new HistorialLectura(pacienteId, partes[1].trim(), Instant.now().plus(Duration.ofHours(12)));
    }
}
