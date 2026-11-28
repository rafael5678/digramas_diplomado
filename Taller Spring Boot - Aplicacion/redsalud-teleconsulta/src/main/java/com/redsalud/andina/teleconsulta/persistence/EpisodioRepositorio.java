package com.redsalud.andina.teleconsulta.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data para la tabla de episodios (incluye saveAndFlush, usado al sincronizar). */
public interface EpisodioRepositorio extends JpaRepository<Episodio, String> {
}
