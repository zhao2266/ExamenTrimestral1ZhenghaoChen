# Veterinaria – Acceso a Datos

Aplicación Java (Maven) para una clínica veterinaria que gestiona **mascotas** y sus **visitas**.
Resuelve las historias de usuario H1–H9 con tres servicios independientes: ficheros, JDBC y Hibernate.

## Requisitos

- Java 21
- Maven 3.9+
- MySQL 8 en `localhost:3307`

## Instalación

```bash
git clone <https://github.com/zhao2266/ExamenTrimestral1ZhenghaoChen>
cd veterinaria
```

1. Crea la base de datos y las tablas ejecutando `src/main/resources/schema.sql` (Anexo A del enunciado).
2. Ajusta usuario y contraseña en **dos** sitios, porque cada servicio gestiona su propia conexión:
   - `src/main/resources/db.properties` (JdbcService)
   - `src/main/resources/hibernate.cfg.xml` (HibernateService)

## Uso

```bash
mvn compile exec:java
```

`Main` prueba cada historia en orden, partiendo de la base de datos **vacía**. Para repetir la prueba
hay que vaciarla antes: `DROP DATABASE veterinaria;` y volver a ejecutar `schema.sql`.
Las agendas de H2 se generan en la carpeta `salida/` (ignorada por Git).

Estructura
```
src/main/java/com/cesur/veterinaria
├── Main.java prueba H1..H9 en orden
├── config/SessionFactoryProvider singleton de la SessionFactory
├── exception/ServicioException error unchecked de los servicios
├── model/
│ ├── Mascota, Visita entidades (1 Mascota ↔ N Visita, bidireccional)
│ ├── MascotaJson, VisitaJson records que reflejan mascotas.json
│ └── VisitaCara resultado de H9
└── service/
 ├── FicherosService H1, H2 (Jackson + java.nio)
 ├── JdbcService H3, H4, H5 (DriverManager + PreparedStatement)
 └── HibernateService H6, H7, H8, H9 (Hibernate ORM)
mascotas.json datos de entrada
```

## Historias de usuario

| Historia | Servicio | Método |
|---|---|---|
| H1 | FicherosService | `leerMascotas` |
| H2 | FicherosService | `generarAgenda` |
| H3 | JdbcService | `importarMascotas` |
| H4 | JdbcService | `registrarVisita` (transacción) |
| H5 | JdbcService | `facturacionPorMascota` |
| H6 | HibernateService | `guardarMascotaConVisitas` |
| H7 | HibernateService | `buscarFichaCompleta` |
| H8 | HibernateService | `moverVisita` |
| H9 | HibernateService | `visitasCaras` |

## Decisiones de diseño

- **Tres servicios independientes**: no se llaman entre sí ni comparten transacción; `Main` los orquesta.
- **Sin interfaces ni repositorios**: con tres servicios independientes no aportan nada, así que se evitan por simplicidad.
- **Records para el JSON, entidades para la BD**: los records se convierten con `toEntity()` antes de guardarlos con Hibernate.
- **JDBC**: `PreparedStatement` siempre, `try-with-resources`, y `setAutoCommit(false)` + `commit`/`rollback` en H3 y H4.
- **Hibernate**: relación bidireccional con `cascade = ALL` en `Mascota.visitas`; `join fetch` para evitar `LazyInitializationException`.
