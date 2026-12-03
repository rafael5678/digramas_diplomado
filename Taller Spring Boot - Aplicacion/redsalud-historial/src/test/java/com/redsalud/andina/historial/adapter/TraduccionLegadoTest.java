package com.redsalud.andina.historial.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Pruebas unitarias de la capa anticorrupción: el mapa de traducción del ADR-002. */
class TraduccionLegadoTest {

    @Test
    void traduceElTextoDelLegadoAlResumenNuestro() {
        // "p-1|Control prenatal" (formato del legado) → resumen "Control prenatal" (modelo nuestro).
        var lectura = TraduccionLegado.aCanonico("p-1", "p-1|Control prenatal");
        assertThat(lectura.getResumen()).isEqualTo("Control prenatal");
    }

    @Test
    void rechazaUnTextoQueNoTraeResumen() {
        // Sin el separador "|" no hay resumen: la ACL no deja pasar el dato mal formado.
        assertThatThrownBy(() -> TraduccionLegado.aCanonico("p-1", "sin-separador"))
                .isInstanceOf(FormatoLegadoInvalido.class);
    }
}
