package com.redsalud.andina.acceso.politica;

/**
 * Lo que alguien quiere hacer, con el requisito funcional del que sale. La política decide sobre ACCIONES,
 * no sobre URLs: así la misma regla vale para la API, la cola o una pantalla.
 */
public enum Accion {

    RESERVAR_CUPO("RF-02"),
    PARTICIPAR_TELECONSULTA("RF-03"),
    CERRAR_EPISODIO("RF-03"),
    ADJUNTAR_EXAMEN("RF-04"),
    FIRMAR_RECETA("RF-05"),
    LEER_HISTORIAL("RF-06"),
    SEGUIR_INTERCONSULTAS("RF-07"),
    CONSULTAR_AUDITORIA("RF-08"),
    SINCRONIZAR("RF-09"),
    CONSULTAR_REPORTES("RF-10");

    private final String requisito;

    Accion(String requisito) {
        this.requisito = requisito;
    }

    public String requisito() {
        return requisito;
    }
}
