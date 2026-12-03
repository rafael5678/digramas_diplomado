package com.redsalud.andina.agenda.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio de Spring Data: con solo declarar la interfaz se obtienen findById, save, delete, etc.
 * para la entidad {@link Cupo} con llave {@code String}. Spring genera la implementación al arrancar.
 */
public interface CupoRepositorio extends JpaRepository<Cupo, String> {

    /** Consulta derivada del nombre: SELECT * FROM agenda.cupo WHERE paciente_id = ? */
    List<Cupo> findByPacienteId(String pacienteId);
}
