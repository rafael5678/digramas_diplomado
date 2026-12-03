package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

/** ADAPTADOR · Implementa la bandeja de salida (outbox) sobre la tabla {@code sincronizacion.evento_saliente}. */
@Repository
public class BandejaDeSalidaJpa implements BandejaDeSalida {

    private final EventoSalienteJpaRepository filas;
    private final EntityManager entityManager;
    private final SerializadorDeEventos serializador;
    private final Clock reloj;

    public BandejaDeSalidaJpa(EventoSalienteJpaRepository filas, EntityManager entityManager,
                              SerializadorDeEventos serializador, Clock reloj) {
        this.filas = filas;
        this.entityManager = entityManager;
        this.serializador = serializador;
        this.reloj = reloj;
    }

    @Override
    public void guardar(List<EventoClinico> eventos) {
        Instant ahora = Instant.now(reloj);
        IntStream.range(0, eventos.size())
                .mapToObj(orden -> fila(eventos.get(orden), ahora, orden))
                .forEach(entityManager::persist);
    }

    private EventoSalienteEntity fila(EventoClinico evento, Instant ahora, int orden) {
        return EventoSalienteEntity.pendiente(evento.eventoId(), evento.agregadoId(), serializador.tipoDe(evento),
                serializador.aJson(evento), ahora, orden);
    }

    @Override
    public List<EventoPendiente> pendientes(int maximo) {
        return filas.findByEstadoOrderByCreadoEnAscOrdenAsc(EstadoPublicacion.PENDIENTE, Limit.of(maximo)).stream()
                .map(fila -> new EventoPendiente(serializador.desdeJson(fila.tipo(), fila.payload()), fila.intentos()))
                .toList();
    }

    @Override
    public void marcarPublicado(String eventoId, Instant publicadoEn) {
        filas.findById(eventoId).ifPresent(fila -> fila.marcarPublicado(publicadoEn));
    }

    @Override
    public void registrarFallo(String eventoId, String error) {
        filas.findById(eventoId).ifPresent(fila -> fila.registrarFallo(error));
    }
}
