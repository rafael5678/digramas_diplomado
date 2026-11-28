package com.redsalud.andina.acceso.politica;

import java.util.Optional;
import java.util.Set;

/**
 * ATRIBUTOS DEL RECURSO sobre el que se actúa. Los reúne la API consultando a los módulos dueños de cada
 * dato (en el vocabulario de ABAC, los módulos son los "Policy Information Points").
 *
 * <p>Se arma con métodos que se encadenan y nunca modifican el original:
 * {@code ContextoDelRecurso.ninguno().delCentro("centro-3").delPaciente("p-1")}.</p>
 *
 * @param centros       centros a los que pertenece el recurso (vacío = no se sabe o no aplica)
 * @param pacienteId    paciente dueño del recurso
 * @param redId         red a la que pertenece
 * @param especialistas especialistas con relación clínica con el recurso (su cupo, su paciente)
 */
public record ContextoDelRecurso(Set<String> centros, Optional<String> pacienteId, Optional<String> redId,
                                 Set<String> especialistas) {

    public ContextoDelRecurso {
        centros = Set.copyOf(centros);
        especialistas = Set.copyOf(especialistas);
    }

    public static ContextoDelRecurso ninguno() {
        return new ContextoDelRecurso(Set.of(), Optional.empty(), Optional.empty(), Set.of());
    }

    public ContextoDelRecurso delCentro(String centro) {
        return conCentros(Set.of(centro));
    }

    public ContextoDelRecurso conCentros(Set<String> nuevos) {
        return new ContextoDelRecurso(nuevos, pacienteId, redId, especialistas);
    }

    public ContextoDelRecurso delPaciente(Optional<String> paciente) {
        return new ContextoDelRecurso(centros, paciente, redId, especialistas);
    }

    public ContextoDelRecurso deLaRed(String red) {
        return new ContextoDelRecurso(centros, pacienteId, Optional.of(red), especialistas);
    }

    public ContextoDelRecurso conEspecialistas(Set<String> nuevos) {
        return new ContextoDelRecurso(centros, pacienteId, redId, nuevos);
    }
}
