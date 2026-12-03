package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RepositorioEstados;
import com.redsalud.andina.sincronizacion.dominio.EstadoClinico;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** ADAPTADOR · Implementa {@link RepositorioEstados} con JPA, traduciendo entre la entidad y el dominio. */
@Repository
public class RepositorioEstadosJpa implements RepositorioEstados {

    private final EstadoClinicoJpaRepository filas;
    private final EntityManager entityManager;

    public RepositorioEstadosJpa(EstadoClinicoJpaRepository filas, EntityManager entityManager) {
        this.filas = filas;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<EstadoClinico> buscar(String agregadoId) {
        return filas.findById(agregadoId).map(EstadoClinicoEntity::aDominio);
    }

    /** Si la fila existe se actualiza (y su {@code @Version} protege la carrera); si no, se inserta. */
    @Override
    public void guardar(EstadoClinico estado) {
        filas.findById(estado.agregadoId()).ifPresentOrElse(
                fila -> fila.copiar(estado),
                () -> entityManager.persist(EstadoClinicoEntity.desde(estado)));
    }
}
