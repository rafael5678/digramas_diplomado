package com.redsalud.andina.receta.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data para la tabla receta.outbox. */
public interface OutboxRepositorio extends JpaRepository<MensajeOutbox, String> {
}
