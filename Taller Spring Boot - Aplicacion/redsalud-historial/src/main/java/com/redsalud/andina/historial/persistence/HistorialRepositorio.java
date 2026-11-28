package com.redsalud.andina.historial.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data para la copia local del historial. */
public interface HistorialRepositorio extends JpaRepository<HistorialLectura, String> {
}
