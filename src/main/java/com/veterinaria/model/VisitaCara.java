package com.veterinaria.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Resultado de H9: datos de una visita cara junto con el nombre de la mascota y de su dueño.
 */
public record VisitaCara(LocalDate fecha,
                         String motivo,
                         BigDecimal importe,
                         String nombreMascota,
                         String nombreDueno) {
}
