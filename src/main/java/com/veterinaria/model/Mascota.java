package com.veterinaria.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Entidad Mascota (lado 1 de la relación 1-N con Visita).
 */
@Entity
@Table(name = "mascota")
@Getter
@Setter
@NoArgsConstructor
@ToString
public class Mascota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(nullable = false, length = 30)
    private String especie;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(name = "nombre_dueno", nullable = false, length = 80)
    private String nombreDueno;

    @Column(name = "telefono_dueno", length = 20)
    private String telefonoDueno;

    @Column(name = "ultima_visita")
    private LocalDate ultimaVisita;

    // Lado inverso (la FK está en Visita). Sin orphanRemoval: mover una visita
    // a otra mascota (H8) no debe borrarla.
    @OneToMany(mappedBy = "mascota", cascade = CascadeType.ALL)
    @OrderBy("fecha ASC, id ASC")
    @ToString.Exclude
    private List<Visita> visitas = new ArrayList<>();

    /** Mantiene sincronizados los dos lados de la relación bidireccional. */
    public void addVisita(Visita visita) {
        visitas.add(visita);
        visita.setMascota(this);
    }
}
