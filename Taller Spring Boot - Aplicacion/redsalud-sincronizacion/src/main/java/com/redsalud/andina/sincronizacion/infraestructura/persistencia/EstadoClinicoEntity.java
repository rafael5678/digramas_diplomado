package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.dominio.EstadoClinico;
import com.redsalud.andina.sincronizacion.dominio.TipoRecurso;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Entidad JPA de {@code sincronizacion.estado_clinico}. Tiene DOS versiones con propósitos distintos:
 * <ul>
 *   <li>{@code version}: versión de NEGOCIO, la que el centro manda como {@code versionBase}. La sube el dominio.</li>
 *   <li>{@code bloqueo}: {@code @Version} de JPA. Si dos lotes distintos modifican el mismo recurso al mismo
 *       tiempo, el segundo en confirmar falla en vez de pisar al primero (bloqueo optimista).</li>
 * </ul>
 */
@Entity
@Table(schema = "sincronizacion", name = "estado_clinico")
public class EstadoClinicoEntity {

    @Id
    @Column(name = "agregado_id")
    private String agregadoId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_recurso", nullable = false)
    private TipoRecurso tipoRecurso;

    @Column(nullable = false)
    private long version;

    @Version
    private long bloqueo;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "sincronizacion", name = "estado_campo", joinColumns = @JoinColumn(name = "agregado_id"))
    @MapKeyColumn(name = "nombre")
    private Map<String, CampoEmbebido> campos = new HashMap<>();

    protected EstadoClinicoEntity() {
        // Requerido por JPA.
    }

    static EstadoClinicoEntity desde(EstadoClinico estado) {
        EstadoClinicoEntity fila = new EstadoClinicoEntity();
        fila.agregadoId = estado.agregadoId();
        fila.tipoRecurso = estado.tipo();
        fila.copiar(estado);
        return fila;
    }

    /** Lleva el estado del dominio a la fila ya cargada (JPA detecta el cambio y hace el UPDATE). */
    void copiar(EstadoClinico estado) {
        version = estado.version();
        campos.clear();
        estado.campos().forEach((nombre, valor) -> campos.put(nombre, CampoEmbebido.desde(valor)));
    }

    EstadoClinico aDominio() {
        return new EstadoClinico(agregadoId, tipoRecurso, version, campos.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entrada -> entrada.getValue().aDominio())));
    }
}
