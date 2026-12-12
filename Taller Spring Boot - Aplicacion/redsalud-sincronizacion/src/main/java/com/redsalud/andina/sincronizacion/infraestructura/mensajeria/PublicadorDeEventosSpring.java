package com.redsalud.andina.sincronizacion.infraestructura.mensajeria;

import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.CambioClinicoSincronizado;
import com.redsalud.andina.comun.ValoresEnConflicto;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.PublicadorDeEventos;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.CambioAplicado;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.CambioRechazado;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.ConflictoResuelto;
import com.redsalud.andina.sincronizacion.dominio.TipoRecurso;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * ADAPTADOR · Traduce los eventos del dominio de Sincronización a los eventos compartidos de
 * {@code redsalud-comun} y los entrega con el bus de eventos de Spring (dentro del proceso).
 *
 * <p>Capa anticorrupción hacia afuera: los demás módulos ven {@code CambioClinicoSincronizado},
 * {@code ValoresEnConflicto} y {@code AccesoClinico}, nunca las clases internas de este módulo. Si un
 * consumidor falla, la excepción sube y el evento queda pendiente para la próxima pasada.</p>
 *
 * <p>El dominio solo conoce el puerto {@code PublicadorDeEventos}; por eso este
 * adaptador puede sustituirse en pruebas sin levantar un broker ni Spring.</p>
 */
@Component
public class PublicadorDeEventosSpring implements PublicadorDeEventos {

    private final ApplicationEventPublisher bus;

    public PublicadorDeEventosSpring(ApplicationEventPublisher bus) {
        this.bus = bus;
    }

    @Override
    public void publicar(EventoClinico evento) {
        switch (evento) {
            case CambioAplicado cambio -> {
                bus.publishEvent(new CambioClinicoSincronizado(cambio.eventoId(), cambio.agregadoId(),
                        cambio.tipo().name(), cambio.campo(), cambio.valor(), cambio.version(), cambio.actorId(),
                        !cambio.tipo().esCritico()));
                bus.publishEvent(new AccesoClinico(cambio.actorId(), recurso(cambio.tipo(), cambio.agregadoId()),
                        "sincronizacion:" + cambio.campo(), true));
            }
            case ConflictoResuelto conflicto -> bus.publishEvent(new ValoresEnConflicto(
                    conflicto.agregadoId() + "#" + conflicto.campo(), conflicto.valorVigente(), conflicto.valorEntrante()));
            case CambioRechazado rechazo -> bus.publishEvent(new AccesoClinico(rechazo.actorId(),
                    recurso(rechazo.tipo(), rechazo.agregadoId()),
                    "rechazado:" + rechazo.motivo() + ":base=" + rechazo.versionBase() + "|actual=" + rechazo.versionActual(),
                    false));
        }
    }

    private static String recurso(TipoRecurso tipo, String agregadoId) {
        return tipo.name().toLowerCase() + ":" + agregadoId;
    }
}
