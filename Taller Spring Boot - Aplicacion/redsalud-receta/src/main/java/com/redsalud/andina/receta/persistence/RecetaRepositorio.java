package com.redsalud.andina.receta.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data para la tabla receta.receta. */
public interface RecetaRepositorio extends JpaRepository<Receta, String> {
}
