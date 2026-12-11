package com.veterinaria.service;

import com.veterinaria.exception.ServicioException;
import com.veterinaria.model.MascotaJson;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Servicio de ficheros: lee mascotas.json (H1) y genera la agenda diaria en texto (H2).
 * No usa base de datos.
 */
public class FicherosService {

    private static final Logger LOGGER = Logger.getLogger(FicherosService.class.getName());

    // JavaTimeModule permite a Jackson convertir "yyyy-MM-dd" en LocalDate
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * H1: carga el JSON en memoria.
     *
     * @param fichero ruta de mascotas.json (puede contener una lista vacía)
     * @return lista de mascotas con sus visitas
     * @throws ServicioException si el fichero no existe o no es un JSON válido
     */
    public List<MascotaJson> leerMascotas(Path fichero) {
        try {
            return mapper.readValue(fichero.toFile(), new TypeReference<List<MascotaJson>>() {
            });
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Error leyendo " + fichero, e);
            throw new ServicioException("No se pudo leer " + fichero, e);
        }
    }

    /**
     * H2: guarda en un fichero de texto la agenda de un día, con las visitas de esa fecha
     * ordenadas por nombre de mascota. Si no hay visitas, el fichero se genera y lo indica.
     *
     * @param mascotas        mascotas leídas con {@link #leerMascotas(Path)}
     * @param dia             día de la agenda (se elige al llamar al método)
     * @param directorioSalida carpeta donde se crea agenda-yyyy-MM-dd.txt
     * @return ruta del fichero generado
     */
    public Path generarAgenda(List<MascotaJson> mascotas, LocalDate dia, Path directorioSalida) {
        List<EntradaAgenda> entradas = mascotas.stream()
                .flatMap(m -> m.visitas().stream()
                        .filter(v -> dia.equals(v.fecha()))
                        .map(v -> new EntradaAgenda(m.nombre(), v.motivo())))
                .sorted(Comparator.comparing(EntradaAgenda::mascota, String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<String> lineas = new ArrayList<>();
        lineas.add("AGENDA DEL " + dia);
        lineas.add("=".repeat(20));
        if (entradas.isEmpty()) {
            lineas.add("No hay visitas para este día.");
        } else {
            entradas.forEach(e -> lineas.add(e.mascota() + " - " + e.motivo()));
        }
        lineas.add("");
        lineas.add("Total de visitas: " + entradas.size());

        Path fichero = directorioSalida.resolve("agenda-" + dia + ".txt");
        try {
            Files.createDirectories(directorioSalida);
            Files.write(fichero, lineas);
            return fichero;
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Error escribiendo " + fichero, e);
            throw new ServicioException("No se pudo escribir la agenda " + fichero, e);
        }
    }

    /** Línea de la agenda: solo lo que se muestra (mascota y motivo). */
    private record EntradaAgenda(String mascota, String motivo) {
    }
}
