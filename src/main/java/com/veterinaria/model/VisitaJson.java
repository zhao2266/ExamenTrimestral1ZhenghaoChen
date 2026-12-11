package com.veterinaria.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisitaJson(LocalDate fecha, String motivo, BigDecimal importe) {

    /** Convierte el record en una entidad lista para guardar con Hibernate. */
    public Visita toEntity() {
        Visita visita = new Visita();
        visita.setFecha(fecha);
        visita.setMotivo(motivo);
        visita.setImporte(importe);
        return visita;
    }
}
