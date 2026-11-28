package com.redsalud.andina.teleconsulta.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data: tabla teleconsulta.examen. */
public interface ExamenRepositorio extends JpaRepository<Examen, String> {

    long countByEpisodioId(String episodioId);
}
