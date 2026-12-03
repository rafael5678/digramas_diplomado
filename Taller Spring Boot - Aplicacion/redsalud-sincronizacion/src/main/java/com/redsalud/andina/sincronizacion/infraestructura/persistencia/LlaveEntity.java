package com.redsalud.andina.sincronizacion.infraestructura.persistencia;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves.LlaveProcesada;
import com.redsalud.andina.sincronizacion.dominio.Huella;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Entidad JPA de {@code sincronizacion.llave_idempotencia}. Es un detalle de persistencia: el resto del
 * código trabaja con {@link LlaveProcesada}, y esta clase solo traduce en los dos sentidos.
 */
@Entity
@Table(schema = "sincronizacion", name = "llave_idempotencia")
public class LlaveEntity {

    @Id
    private String clave; // PRIMARY KEY: dos peticiones con la misma llave no pueden guardarse las dos.

    @Column(nullable = false, length = 64)
    private String huella;

    @Column(name = "procesada_en", nullable = false)
    private Instant procesadaEn;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "sincronizacion", name = "llave_resultado", joinColumns = @JoinColumn(name = "clave"))
    @OrderColumn(name = "orden") // Mantiene el orden del lote para devolver exactamente la misma respuesta.
    private List<ResultadoEmbebido> resultados = new ArrayList<>();

    protected LlaveEntity() {
        // Requerido por JPA.
    }

    static LlaveEntity desde(LlaveProcesada llave) {
        LlaveEntity fila = new LlaveEntity();
        fila.clave = llave.llave().valor();
        fila.huella = llave.huella().hex();
        fila.procesadaEn = llave.procesadaEn();
        fila.resultados = new ArrayList<>(llave.resultados().stream().map(ResultadoEmbebido::desde).toList());
        return fila;
    }

    LlaveProcesada aDominio() {
        return new LlaveProcesada(new LlaveIdempotencia(clave), new Huella(huella),
                resultados.stream().map(ResultadoEmbebido::aDominio).toList(), procesadaEn);
    }
}
