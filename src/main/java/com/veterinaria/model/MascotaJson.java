package com.veterinaria.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Comparator;
import java.time.LocalDate;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MascotaJson(String nombre,
                          String especie,
                          LocalDate fechaNacimiento,
                          String nombreDueno,
                          String telefonoDueno,
                          List<VisitaJson> visitas) {

    /** Constructor compacto: una mascota sin visitas tiene una lista vacía, nunca null. */
    public MascotaJson {
        visitas = visitas == null ? List.of() : visitas;
    }

    /** Fecha de la visita más reciente, o null si no tiene visitas. */
    public LocalDate ultimaVisita() {
        return visitas.stream()
                .map(VisitaJson::fecha)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    /** Convierte el record (y sus visitas) en una entidad lista para guardar con Hibernate. */
    public Mascota toEntity() {
        Mascota mascota = new Mascota();
        mascota.setNombre(nombre);
        mascota.setEspecie(especie);
        mascota.setFechaNacimiento(fechaNacimiento);
        mascota.setNombreDueno(nombreDueno);
        mascota.setTelefonoDueno(telefonoDueno);
        visitas.forEach(v -> mascota.addVisita(v.toEntity()));
        return mascota;
    }
}
