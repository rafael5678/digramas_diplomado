package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * ADAPTADOR · Implementa el puerto {@link RegistroDeLlaves} con JPA.
 *
 * <p>{@code @Repository} hace que Spring traduzca los errores de la base de datos (por ejemplo, la PRIMARY KEY
 * duplicada) a {@code DataIntegrityViolationException}, que la unidad de trabajo convierte en una carrera.</p>
 */
@Repository
public class RegistroDeLlavesJpa implements RegistroDeLlaves {

    private final LlaveJpaRepository filas;
    private final EntityManager entityManager;

    public RegistroDeLlavesJpa(LlaveJpaRepository filas, EntityManager entityManager) {
        this.filas = filas;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<LlaveProcesada> buscar(LlaveIdempotencia llave) {
        return filas.findById(llave.valor()).map(LlaveEntity::aDominio);
    }

    /**
     * {@code persist} es un INSERT puro: si la llave ya existe, falla. ({@code save} con un id asignado haría
     * {@code merge}, que podría sobrescribir la fila de otra petición.) {@code flush} lo ejecuta ya, para
     * detectar la carrera aquí y no al final.
     */
    @Override
    public void registrar(LlaveProcesada llave) {
        entityManager.persist(LlaveEntity.desde(llave));
        entityManager.flush();
    }
}
