package com.redsalud.andina.interconsulta.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data para la tabla de interconsultas. */
public interface InterconsultaRepositorio extends JpaRepository<Interconsulta, String> {
    // Consulta derivada del nombre: Spring genera "select ... where cupo_id = ?" sin escribir SQL.
    Optional<Interconsulta> findByCupoId(String cupoId);
}
