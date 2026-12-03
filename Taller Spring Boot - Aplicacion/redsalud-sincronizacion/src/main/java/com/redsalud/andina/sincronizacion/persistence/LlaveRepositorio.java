package com.redsalud.andina.sincronizacion.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;

public interface LlaveRepositorio extends JpaRepository<LlaveGuardada, String> {
    @Query(value = "select id from sincronizacion.bloqueo where id = ?1 for update", nativeQuery = true)
    int bloquear(int grupo);
}
