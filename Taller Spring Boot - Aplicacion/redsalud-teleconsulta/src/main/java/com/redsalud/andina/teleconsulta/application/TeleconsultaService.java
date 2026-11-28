package com.redsalud.andina.teleconsulta.application;

import com.redsalud.andina.comun.AccesoClinico;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.comun.ConsultaCerrada;
import com.redsalud.andina.teleconsulta.persistence.Episodio;
import com.redsalud.andina.teleconsulta.persistence.EpisodioRepositorio;
import com.redsalud.andina.teleconsulta.persistence.Examen;
import com.redsalud.andina.teleconsulta.persistence.ExamenRepositorio;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Módulo TELECONSULTA (RF-03, RF-04): el episodio de atención y su cierre.
 *
 * <p>La sincronización offline ya no pasa por aquí directamente: la resuelve el módulo Sincronización y este
 * módulo se entera por el evento {@code CambioClinicoSincronizado} (ver {@link ConsumidorCambiosClinicos}).</p>
 */
@Service
public class TeleconsultaService {

    static final String SIN_CUPO = "sin-cupo";

    private final EpisodioRepositorio episodios;            // Tabla teleconsulta.episodio
    private final ExamenRepositorio examenes;               // Tabla teleconsulta.examen
    private final ApplicationEventPublisher eventos;

    public TeleconsultaService(EpisodioRepositorio episodios, ExamenRepositorio examenes,
                               ApplicationEventPublisher eventos) {
        this.episodios = episodios;
        this.examenes = examenes;
        this.eventos = eventos;
    }

    /**
     * Garantiza que exista el episodio sobre el que un centro escribió notas o signos sin conexión.
     * Idempotente: si ya existe, no hace nada.
     */
    @Transactional
    public void asegurarEpisodio(String episodioId) {
        if (!episodios.existsById(episodioId)) {
            episodios.save(new Episodio(episodioId, SIN_CUPO));
        }
    }

    /** Cierra el episodio de teleconsulta (lo llama la API en línea, no la cola offline). */
    @Transactional
    public void cerrar(String episodioId, String cupoId, Actor actor) {
        // Si el episodio no existe todavía (esqueleto), lo crea para poder cerrarlo.
        Episodio episodio = episodios.findById(episodioId).orElseGet(() -> new Episodio(episodioId, cupoId));
        episodio.cerrar();
        episodios.save(episodio);
        // Interconsulta lo escucha después del commit y pasa a ATENDIDA.
        eventos.publishEvent(new ConsultaCerrada(episodioId, cupoId));
        // Auditoría: quién cerró qué episodio.
        eventos.publishEvent(new AccesoClinico(actor.id(), "episodio:" + episodioId, "cierre", true));
    }

    /** RF-04 · Adjunta un examen a un episodio existente y lo audita. */
    @Transactional
    public String adjuntarExamen(String episodioId, String nombre, Actor actor) {
        if (!episodios.existsById(episodioId)) {
            throw new EpisodioNoEncontrado(episodioId);
        }
        String id = UUID.randomUUID().toString();
        examenes.save(new Examen(id, episodioId, nombre, actor.id(), Instant.now()));
        eventos.publishEvent(new AccesoClinico(actor.id(), "episodio:" + episodioId, "examen:" + nombre, true));
        return id;
    }

    /** RF-03 · Estado del episodio para quien participa en la teleconsulta. */
    @Transactional(readOnly = true)
    public Optional<String> estadoDe(String episodioId) {
        return episodios.findById(episodioId).map(episodio -> episodio.isCerrado() ? "CERRADO" : "ABIERTO");
    }

    /** Atributo para las reglas de acceso: el cupo del episodio (de ahí salen especialista, paciente y centro). */
    @Transactional(readOnly = true)
    public Optional<String> cupoDe(String episodioId) {
        return episodios.findById(episodioId).map(Episodio::getCupoId);
    }
}
