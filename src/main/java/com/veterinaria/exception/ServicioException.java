package com.veterinaria.exception;

/**
 * Error de la capa de servicios. Es unchecked para no exponer SQLException,
 * IOException ni HibernateException fuera de cada servicio.
 */
public class ServicioException extends RuntimeException {

    public ServicioException(String mensaje) {
        super(mensaje);
    }

    public ServicioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
