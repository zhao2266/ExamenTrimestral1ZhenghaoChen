package com.veterinaria.service;

import com.veterinaria.config.SessionFactoryProvider;
import com.veterinaria.exception.ServicioException;
import com.veterinaria.model.Mascota;
import com.veterinaria.model.VisitaCara;
import com.veterinaria.model.Visita;
import org.hibernate.HibernateException;
import org.hibernate.SessionFactory;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Servicio Hibernate: accede a la base de datos "veterinaria" a través del ORM,
 * con su propia SessionFactory (hibernate.cfg.xml). No comparte transacción con JdbcService.
 */
public class HibernateService {

    private static final Logger LOGGER = Logger.getLogger(HibernateService.class.getName());

    private final SessionFactory sessionFactory = SessionFactoryProvider.get();

    /**
     * H6: guarda una mascota nueva junto con sus visitas en una sola operación
     * (una transacción; las visitas se guardan en cascada).
     *
     * @return id generado para la mascota
     */
    public int guardarMascotaConVisitas(Mascota mascota) {
        try {
            mascota.getVisitas().stream()
                    .map(Visita::getFecha)
                    .max(Comparator.naturalOrder())
                    .ifPresent(mascota::setUltimaVisita);
            sessionFactory.inTransaction(session -> session.persist(mascota));
            return mascota.getId();
        } catch (HibernateException e) {
            LOGGER.log(Level.SEVERE, "Error guardando la mascota " + mascota.getNombre(), e);
            throw new ServicioException("No se pudo guardar la mascota " + mascota.getNombre(), e);
        }
    }

    /**
     * H7: ficha completa de una mascota con todas sus visitas.
     * Usa "join fetch" para cargar las visitas (son LAZY) antes de cerrar la sesión.
     *
     * @return la mascota con sus visitas, o vacío si no existe
     */
    public Optional<Mascota> buscarFichaCompleta(int mascotaId) {
        try {
            return sessionFactory.fromSession(session -> session.createQuery(
                            "select m from Mascota m left join fetch m.visitas where m.id = :id", Mascota.class)
                    .setParameter("id", mascotaId)
                    .uniqueResultOptional());
        } catch (HibernateException e) {
            LOGGER.log(Level.SEVERE, "Error buscando la ficha de la mascota " + mascotaId, e);
            throw new ServicioException("No se pudo buscar la mascota " + mascotaId, e);
        }
    }

    /**
     * H8: pasa una visita de la mascota equivocada a otra mascota, conservando fecha, motivo e importe.
     * Se cambian los dos lados de la relación y Hibernate actualiza la FK mascota_id.
     *
     * @param visitaId          id de la visita a corregir
     * @param mascotaDestinoId  id de la mascota que debe tener la visita
     * @throws ServicioException si la visita o la mascota destino no existen
     */
    public void moverVisita(int visitaId, int mascotaDestinoId) {
        try {
            sessionFactory.inTransaction(session -> {
                Visita visita = session.find(Visita.class, visitaId);
                if (visita == null) {
                    throw new ServicioException("No existe la visita con id " + visitaId);
                }
                Mascota destino = session.find(Mascota.class, mascotaDestinoId);
                if (destino == null) {
                    throw new ServicioException("No existe la mascota destino con id " + mascotaDestinoId);
                }
                Mascota origen = visita.getMascota();
                if (origen.getId().equals(destino.getId())) {
                    return;
                }
                origen.getVisitas().remove(visita);
                destino.addVisita(visita);
            });
        } catch (HibernateException e) {
            LOGGER.log(Level.SEVERE, "Error moviendo la visita " + visitaId, e);
            throw new ServicioException("No se pudo mover la visita " + visitaId, e);
        }
    }

    /**
     * H9: visitas cuyo importe supera un mínimo, de mayor a menor importe,
     * con el nombre de la mascota y de su dueño.
     *
     * @param importeMinimo importe a superar (estrictamente mayor)
     */
    public List<VisitaCara> visitasCaras(BigDecimal importeMinimo) {
        String hql = "select new com.veterinaria.model.VisitaCara("
                + "v.fecha, v.motivo, v.importe, m.nombre, m.nombreDueno) "
                + "from Visita v join v.mascota m "
                + "where v.importe > :minimo "
                + "order by v.importe desc";
        try {
            return sessionFactory.fromSession(session -> session.createQuery(hql, VisitaCara.class)
                    .setParameter("minimo", importeMinimo)
                    .getResultList());
        } catch (HibernateException e) {
            LOGGER.log(Level.SEVERE, "Error consultando las visitas caras", e);
            throw new ServicioException("No se pudieron consultar las visitas caras", e);
        }
    }
}
