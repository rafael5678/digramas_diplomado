package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data genera la implementación. Solo lo usa {@link RegistroDeLlavesJpa}. */
public interface LlaveJpaRepository extends JpaRepository<LlaveEntity, String> {
}
