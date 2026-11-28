package com.redsalud.andina;

import static org.assertj.core.api.Assertions.assertThat;

import com.redsalud.andina.teleconsulta.persistence.EpisodioRepositorio;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

/**
 * RN-17 · Prueba que el outbox se vacía SOLO, sin que nadie llame al publicador: era lo que faltaba.
 *
 * <p>Esta prueba sí deja correr el {@code @Scheduled} (cada 200 ms) y usa su propia base en memoria, para no
 * interferir con {@link EsqueletoTest}. {@code @DirtiesContext} apaga el contexto (y la tarea) al terminar.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "redsalud.sincronizacion.publicacion.pausa-ms=200",
        "spring.datasource.url=jdbc:h2:mem:programada;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
@DirtiesContext
class PublicacionProgramadaTest {

    private static final long ESPERA_MAXIMA_MS = 10_000;

    @Autowired
    TestRestTemplate http;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EpisodioRepositorio episodios;

    @Test
    @DisplayName("RN-17 · La tarea programada publica el outbox sin que nadie la llame")
    void laTareaProgramadaPublicaSola() throws InterruptedException {
        String episodio = "ep-" + UUID.randomUUID();
        ResponseEntity<String> respuesta = sincronizar("lote-" + UUID.randomUUID(), episodio);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(201);

        long limite = System.currentTimeMillis() + ESPERA_MAXIMA_MS;
        while (pendientes(episodio) > 0 && System.currentTimeMillis() < limite) {
            Thread.sleep(100);
        }

        assertThat(pendientes(episodio)).isZero();
        assertThat(episodios.existsById(episodio)).isTrue();
    }

    private long pendientes(String episodio) {
        return jdbc.queryForObject("select count(*) from sincronizacion.evento_saliente "
                + "where agregado_id = ? and estado = 'PENDIENTE'", Long.class, episodio);
    }

    private ResponseEntity<String> sincronizar(String llave, String episodio) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.set("X-Actor", "medico-1");
        cabeceras.set("X-Rol", "MEDICO_RURAL");
        cabeceras.set("X-Centro", "centro-3");
        cabeceras.set("Idempotency-Key", llave);
        cabeceras.set("Content-Type", "application/json");
        String cuerpo = """
                {"cambios":[{"agregadoId":"%s","tipoRecurso":"SIGNOS_VITALES","campo":"presion","valor":"120/80","versionBase":0,"selladoEn":"2026-11-28T10:00:00Z"}]}
                """.formatted(episodio);
        return http.exchange("/api/sync", HttpMethod.POST, new HttpEntity<>(cuerpo, cabeceras), String.class);
    }
}
