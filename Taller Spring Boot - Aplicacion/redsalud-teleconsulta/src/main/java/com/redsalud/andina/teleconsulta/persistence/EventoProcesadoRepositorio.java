package com.redsalud.andina.teleconsulta.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data: tabla teleconsulta.evento_procesado (deduplicación persistente del consumidor). */
public interface EventoProcesadoRepositorio extends JpaRepository<EventoProcesado, String> {
}
