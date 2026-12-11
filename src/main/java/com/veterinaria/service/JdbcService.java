package com.veterinaria.service;

import com.veterinaria.exception.ServicioException;
import com.veterinaria.model.MascotaJson;
import com.veterinaria.model.VisitaJson;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Servicio JDBC: accede a la base de datos "veterinaria" con su propia conexión
 * (DriverManager) y sentencias SQL con PreparedStatement.
 */
public class JdbcService {

    private static final Logger LOGGER = Logger.getLogger(JdbcService.class.getName());
    private static final String FICHERO_CONFIG = "db.properties";

    private final String url;
    private final String usuario;
    private final String password;

    /** Lee la configuración de la conexión de db.properties (no se escriben credenciales en el código). */
    public JdbcService() {
        Properties config = new Properties();
        try (InputStream in = JdbcService.class.getClassLoader().getResourceAsStream(FICHERO_CONFIG)) {
            if (in == null) {
                throw new ServicioException("No se encuentra " + FICHERO_CONFIG + " en el classpath");
            }
            config.load(in);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Error leyendo la configuración JDBC", e);
            throw new ServicioException("No se pudo leer " + FICHERO_CONFIG, e);
        }
        this.url = config.getProperty("db.url");
        this.usuario = config.getProperty("db.user");
        this.password = config.getProperty("db.password");
    }

    /** Cada operación abre su conexión y la cierra con try-with-resources. */
    private Connection abrirConexion() throws SQLException {
        return DriverManager.getConnection(url, usuario, password);
    }

    /** Comprueba que se puede conectar con la base de datos. */
    public boolean comprobarConexion() {
        try (Connection con = abrirConexion()) {
            return con.isValid(2);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "No se pudo conectar con la base de datos", e);
            return false;
        }
    }

    /**
     * H3: importa a la base de datos solo las mascotas que no existan (mismo nombre y mismo dueño),
     * junto con sus visitas. Ejecutarlo dos veces seguidas inserta 0 mascotas la segunda vez.
     *
     * @param mascotas mascotas leídas del JSON
     * @return número de mascotas insertadas
     */
    public int importarMascotas(List<MascotaJson> mascotas) {
        int insertadas = 0;
        try (Connection con = abrirConexion()) {
            con.setAutoCommit(false);
            try {
                for (MascotaJson mascota : mascotas) {
                    if (existeMascota(con, mascota)) {
                        continue;
                    }
                    int mascotaId = insertarMascota(con, mascota);
                    for (VisitaJson visita : mascota.visitas()) {
                        insertarVisita(con, mascotaId, visita.fecha(), visita.motivo(), visita.importe());
                    }
                    insertadas++;
                }
                con.commit();
                return insertadas;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error importando las mascotas", e);
            throw new ServicioException("No se pudieron importar las mascotas: " + e.getMessage(), e);
        }
    }

    private boolean existeMascota(Connection con, MascotaJson mascota) throws SQLException {
        String sql = "SELECT 1 FROM mascota WHERE nombre = ? AND nombre_dueno = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, mascota.nombre());
            ps.setString(2, mascota.nombreDueno());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int insertarMascota(Connection con, MascotaJson mascota) throws SQLException {
        String sql = "INSERT INTO mascota (nombre, especie, fecha_nacimiento, nombre_dueno, "
                + "telefono_dueno, ultima_visita) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, mascota.nombre());
            ps.setString(2, mascota.especie());
            setFecha(ps, 3, mascota.fechaNacimiento());
            ps.setString(4, mascota.nombreDueno());
            ps.setString(5, mascota.telefonoDueno());
            setFecha(ps, 6, mascota.ultimaVisita());
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se obtuvo el id generado de " + mascota.nombre());
            }
        }
    }

    private void insertarVisita(Connection con, int mascotaId, LocalDate fecha, String motivo,
                                BigDecimal importe) throws SQLException {
        String sql = "INSERT INTO visita (fecha, motivo, importe, mascota_id) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            setFecha(ps, 1, fecha);
            ps.setString(2, motivo);
            ps.setBigDecimal(3, importe);
            ps.setInt(4, mascotaId);
            ps.executeUpdate();
        }
    }

    private void setFecha(PreparedStatement ps, int posicion, LocalDate fecha) throws SQLException {
        if (fecha == null) {
            ps.setNull(posicion, Types.DATE);
        } else {
            ps.setDate(posicion, java.sql.Date.valueOf(fecha));
        }
    }

    /**
     * H4: registra una visita para una mascota existente y actualiza su ultima_visita.
     * Son dos operaciones en una transacción: o se hacen las dos o ninguna.
     *
     * @throws ServicioException si la mascota no existe o falla alguna de las dos operaciones
     */
    public void registrarVisita(int mascotaId, LocalDate fecha, String motivo, BigDecimal importe) {
        try (Connection con = abrirConexion()) {
            con.setAutoCommit(false);
            try {
                if (!existeMascotaPorId(con, mascotaId)) {
                    throw new SQLException("No existe la mascota con id " + mascotaId);
                }
                insertarVisita(con, mascotaId, fecha, motivo, importe);
                actualizarUltimaVisita(con, mascotaId, fecha);
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error registrando la visita", e);
            throw new ServicioException("No se pudo registrar la visita: " + e.getMessage(), e);
        }
    }

    private boolean existeMascotaPorId(Connection con, int mascotaId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT 1 FROM mascota WHERE id = ?")) {
            ps.setInt(1, mascotaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void actualizarUltimaVisita(Connection con, int mascotaId, LocalDate fecha) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("UPDATE mascota SET ultima_visita = ? WHERE id = ?")) {
            setFecha(ps, 1, fecha);
            ps.setInt(2, mascotaId);
            ps.executeUpdate();
        }
    }

    /**
     * H5: importe total facturado por cada mascota, identificada por su id.
     * Las mascotas sin visitas aparecen con total 0.
     *
     * @return mapa id de mascota -> total facturado, ordenado por id
     */
    public Map<Integer, BigDecimal> facturacionPorMascota() {
        String sql = "SELECT m.id, COALESCE(SUM(v.importe), 0) AS total "
                + "FROM mascota m LEFT JOIN visita v ON v.mascota_id = m.id "
                + "GROUP BY m.id ORDER BY m.id";
        Map<Integer, BigDecimal> totales = new LinkedHashMap<>();
        try (Connection con = abrirConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                totales.put(rs.getInt("id"), rs.getBigDecimal("total"));
            }
            return totales;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error calculando la facturación", e);
            throw new ServicioException("No se pudo calcular la facturación: " + e.getMessage(), e);
        }
    }
}
