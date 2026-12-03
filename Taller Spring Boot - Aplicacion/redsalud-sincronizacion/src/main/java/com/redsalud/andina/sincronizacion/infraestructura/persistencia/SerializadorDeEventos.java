package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.CambioAplicado;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.CambioRechazado;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.ConflictoResuelto;
import org.springframework.stereotype.Component;

/**
 * Convierte eventos del dominio a JSON y de vuelta. Vive en la infraestructura para que el dominio no
 * dependa de Jackson. El tipo se guarda aparte para saber a qué clase volver a convertir.
 */
@Component
public class SerializadorDeEventos {

    private final ObjectMapper json;

    public SerializadorDeEventos(ObjectMapper json) {
        this.json = json;
    }

    public String tipoDe(EventoClinico evento) {
        return evento.getClass().getSimpleName();
    }

    public String aJson(EventoClinico evento) {
        try {
            return json.writeValueAsString(evento);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("no se pudo serializar " + tipoDe(evento), error);
        }
    }

    public EventoClinico desdeJson(String tipo, String contenido) {
        try {
            return json.readValue(contenido, claseDe(tipo));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("evento " + tipo + " ilegible en el outbox", error);
        }
    }

    private static Class<? extends EventoClinico> claseDe(String tipo) {
        return switch (tipo) {
            case "CambioAplicado" -> CambioAplicado.class;
            case "ConflictoResuelto" -> ConflictoResuelto.class;
            case "CambioRechazado" -> CambioRechazado.class;
            default -> throw new IllegalStateException("tipo de evento desconocido en el outbox: " + tipo);
        };
    }
}
