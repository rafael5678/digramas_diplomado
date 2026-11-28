package com.redsalud.andina.sincronizacion.aplicacion.servicios;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.PublicarEventosPendientes;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ReportePublicacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida.EventoPendiente;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.PublicadorDeEventos;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.UnidadDeTrabajo;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * CASO DE USO · Publicar lo que quedó en la bandeja de salida (RN-17 a RN-19).
 *
 * <p>Primero publica y después marca: si el proceso cae entre las dos cosas, el evento sale otra vez
 * ("al menos una vez"). Nunca al revés, porque marcar primero puede perder el evento para siempre.</p>
 */
public final class PublicarEventosPendientesService implements PublicarEventosPendientes {

    private final BandejaDeSalida bandeja;
    private final PublicadorDeEventos publicador;
    private final UnidadDeTrabajo unidadDeTrabajo;
    private final Clock reloj;

    public PublicarEventosPendientesService(BandejaDeSalida bandeja, PublicadorDeEventos publicador,
                                            UnidadDeTrabajo unidadDeTrabajo, Clock reloj) {
        this.bandeja = bandeja;
        this.publicador = publicador;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.reloj = reloj;
    }

    @Override
    public ReportePublicacion ejecutar(int maximo) {
        List<EventoPendiente> pendientes = unidadDeTrabajo.enTransaccion(() -> bandeja.pendientes(maximo));
        Set<String> recursosDetenidos = new HashSet<>();
        int publicados = 0;
        int fallidos = 0;
        int postergados = 0;

        for (EventoPendiente pendiente : pendientes) {
            String recurso = pendiente.evento().agregadoId();
            if (recursosDetenidos.contains(recurso)) {
                postergados++; // RN-19: no se adelanta a un evento anterior del mismo recurso que falló.
            } else if (publicar(pendiente)) {
                publicados++;
            } else {
                fallidos++;
                recursosDetenidos.add(recurso);
            }
        }
        return new ReportePublicacion(publicados, fallidos, postergados);
    }

    /** Devuelve si se pudo entregar. Un fallo no detiene la pasada: queda registrado y se reintenta luego. */
    private boolean publicar(EventoPendiente pendiente) {
        String eventoId = pendiente.evento().eventoId();
        try {
            publicador.publicar(pendiente.evento());
        } catch (RuntimeException falla) {
            unidadDeTrabajo.ejecutar(() -> bandeja.registrarFallo(eventoId, describir(falla)));
            return false;
        }
        unidadDeTrabajo.ejecutar(() -> bandeja.marcarPublicado(eventoId, Instant.now(reloj)));
        return true;
    }

    private static String describir(RuntimeException falla) {
        return falla.getClass().getSimpleName() + ": " + String.valueOf(falla.getMessage());
    }
}
