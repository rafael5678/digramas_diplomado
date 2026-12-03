package com.redsalud.andina;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto de arranque del MONOLITO MODULAR: un solo proceso Spring Boot que carga los nueve módulos.
 *
 * <p>Vive en el paquete raíz {@code com.redsalud.andina}, así {@code @SpringBootApplication} escanea los
 * paquetes de todos los módulos (agenda, receta, historial...) y crea sus beans. Cada módulo es un JAR de
 * Maven aparte, pero todos corren juntos (ADR-001: equipo pequeño, un solo despliegue).</p>
 */
@SpringBootApplication
@EnableScheduling // Activa los @Scheduled: el despacho del outbox de Receta y la publicación de Sincronización.
public class RedSaludApplication {

    public static void main(String[] args) {
        SpringApplication.run(RedSaludApplication.class, args);
    }
}
