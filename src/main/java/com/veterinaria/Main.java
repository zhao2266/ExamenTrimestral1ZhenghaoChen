package com.veterinaria;

import com.veterinaria.config.SessionFactoryProvider;
import com.veterinaria.exception.ServicioException;
import com.veterinaria.model.Mascota;
import com.veterinaria.model.MascotaJson;
import com.veterinaria.model.Visita;
import com.veterinaria.model.VisitaJson;
import com.veterinaria.service.FicherosService;
import com.veterinaria.service.HibernateService;
import com.veterinaria.service.JdbcService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Clase principal: prueba cada historia de usuario en orden (H1 a H9),
 * partiendo de la base de datos vacía.
 */
public class Main {

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());
    private static final Path MASCOTAS_JSON = Path.of("mascotas.json");
    private static final Path DIR_SALIDA = Path.of("salida");
    /** Con la base de datos vacía, la primera mascota importada recibe el id 1. */
    private static final int ID_MASCOTA_PRUEBA = 1;

    public static void main(String[] args) {
        LOGGER.info("Veterinaria: prueba de las historias de usuario");
        try {
            FicherosService ficheros = new FicherosService();
            List<MascotaJson> mascotas = probarH1(ficheros);
            probarH2(ficheros, mascotas);
            JdbcService jdbc = new JdbcService();
            probarConexionJdbc(jdbc);
            probarH3(jdbc, mascotas);
            probarH4(jdbc);
            probarH5(jdbc);
            probarConfiguracionHibernate();
            HibernateService hibernate = new HibernateService();
            int idNala = probarH6(hibernate);
            probarH7(hibernate, idNala);
            probarH8(hibernate, idNala);
            probarH9(hibernate);
        } catch (ServicioException e) {
            LOGGER.log(Level.SEVERE, "La prueba se ha interrumpido", e);
        } finally {
            SessionFactoryProvider.close();
        }
    }

    private static void titulo(String texto) {
        System.out.println();
        System.out.println("=== " + texto + " ===");
    }

    private static List<MascotaJson> probarH1(FicherosService ficheros) {
        titulo("H1 leerMascotas");
        List<MascotaJson> mascotas = ficheros.leerMascotas(MASCOTAS_JSON);
        System.out.println("Mascotas leídas: " + mascotas.size());
        mascotas.forEach(m -> System.out.println(" - " + m.nombre() + " (" + m.especie() + "), dueño: "
                + m.nombreDueno() + ", visitas: " + m.visitas().size()));
        return mascotas;
    }

    private static void probarH2(FicherosService ficheros, List<MascotaJson> mascotas) {
        titulo("H2 generarAgenda");
        // Un día con visitas y otro sin ellas
        for (LocalDate dia : List.of(LocalDate.of(2025, 1, 10), LocalDate.of(2000, 1, 1))) {
            Path agenda = ficheros.generarAgenda(mascotas, dia, DIR_SALIDA);
            System.out.println("Fichero generado: " + agenda);
            try {
                Files.readAllLines(agenda).forEach(linea -> System.out.println("  | " + linea));
            } catch (IOException e) {
                throw new ServicioException("No se pudo leer la agenda " + agenda, e);
            }
        }
    }

    private static void probarConexionJdbc(JdbcService jdbc) {
        titulo("Configuración de la conexión JDBC");
        System.out.println(jdbc.comprobarConexion() ? "Conexión JDBC correcta" : "No hay conexión JDBC");
    }

    private static void probarH3(JdbcService jdbc, List<MascotaJson> mascotas) {
        titulo("H3 importarMascotas");
        int primera = jdbc.importarMascotas(mascotas);
        int segunda = jdbc.importarMascotas(mascotas);
        System.out.println("Primera importación: " + primera + " mascotas insertadas");
        System.out.println("Segunda importación: " + segunda + " mascotas insertadas (debe ser 0)");
    }

    private static void probarH4(JdbcService jdbc) {
        titulo("H4 registrarVisita");
        jdbc.registrarVisita(ID_MASCOTA_PRUEBA, LocalDate.of(2025, 3, 1), "Revisión anual", new BigDecimal("40.00"));
        System.out.println("Visita registrada para la mascota " + ID_MASCOTA_PRUEBA);
        try {
            jdbc.registrarVisita(9999, LocalDate.of(2025, 3, 1), "Mascota inexistente", new BigDecimal("10.00"));
        } catch (ServicioException e) {
            System.out.println("Mascota inexistente -> operación revertida: " + e.getMessage());
        }
    }

    private static void probarH5(JdbcService jdbc) {
        titulo("H5 facturacionPorMascota");
        Map<Integer, BigDecimal> totales = jdbc.facturacionPorMascota();
        totales.forEach((id, total) -> System.out.println("Mascota " + id + ": " + total + " €"));
    }

    private static void probarConfiguracionHibernate() {
        titulo("Configuración de Hibernate");
        System.out.println("SessionFactory abierta: " + SessionFactoryProvider.get().isOpen());
    }

    private static int probarH6(HibernateService hibernate) {
        titulo("H6 guardarMascotaConVisitas");
        MascotaJson nala = new MascotaJson("Nala", "Gato", LocalDate.of(2022, 6, 3), "Pedro Gil", "600333444",
                List.of(new VisitaJson(LocalDate.of(2025, 2, 5), "Vacunación", new BigDecimal("30.00")),
                        new VisitaJson(LocalDate.of(2025, 2, 20), "Cirugía", new BigDecimal("220.00"))));
        // Los records del JSON se convierten a entidades antes de guardarlos
        int id = hibernate.guardarMascotaConVisitas(nala.toEntity());
        System.out.println("Mascota Nala guardada con id " + id + " y sus 2 visitas");
        return id;
    }

    private static void probarH7(HibernateService hibernate, int idNala) {
        titulo("H7 buscarFichaCompleta");
        imprimirFicha(hibernate.buscarFichaCompleta(idNala).orElseThrow());
        // La mascota de H4 tiene la ultima_visita actualizada por JDBC
        imprimirFicha(hibernate.buscarFichaCompleta(ID_MASCOTA_PRUEBA).orElseThrow());
        System.out.println("Mascota 9999: " + hibernate.buscarFichaCompleta(9999).isPresent() + " (no existe)");
    }

    private static void imprimirFicha(Mascota ficha) {
        System.out.println(ficha);
        ficha.getVisitas().forEach(v -> System.out.println("    " + v));
    }

    private static void probarH8(HibernateService hibernate, int idNala) {
        titulo("H8 moverVisita");
        Visita cirugia = hibernate.buscarFichaCompleta(idNala).orElseThrow().getVisitas().get(1);
        System.out.println("Se mueve la visita " + cirugia.getId() + " de Nala a la mascota " + ID_MASCOTA_PRUEBA);
        hibernate.moverVisita(cirugia.getId(), ID_MASCOTA_PRUEBA);
        System.out.println("Ficha de Nala tras mover:");
        imprimirFicha(hibernate.buscarFichaCompleta(idNala).orElseThrow());
        System.out.println("Ficha de la mascota " + ID_MASCOTA_PRUEBA + " tras mover:");
        imprimirFicha(hibernate.buscarFichaCompleta(ID_MASCOTA_PRUEBA).orElseThrow());
    }

    private static void probarH9(HibernateService hibernate) {
        titulo("H9 visitasCaras");
        BigDecimal minimo = new BigDecimal("50.00");
        System.out.println("Visitas con importe mayor que " + minimo + " €:");
        hibernate.visitasCaras(minimo).forEach(v -> System.out.println(" - " + v.fecha() + " | " + v.motivo()
                + " | " + v.importe() + " € | " + v.nombreMascota() + " (dueño: " + v.nombreDueno() + ")"));
    }
}
