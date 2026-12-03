package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data genera la consulta a partir del nombre del método. */
public interface EventoSalienteJpaRepository extends JpaRepository<EventoSalienteEntity, String> {

    /** SELECT ... WHERE estado = ? ORDER BY creado_en, orden LIMIT ? */
    List<EventoSalienteEntity> findByEstadoOrderByCreadoEnAscOrdenAsc(EstadoPublicacion estado, Limit limite);

    long countByEstado(EstadoPublicacion estado);
}
