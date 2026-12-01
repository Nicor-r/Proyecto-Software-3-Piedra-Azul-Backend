# Piedra Azul Backend

API REST para la gestion de citas medicas de Piedra Azul. Esta aplicacion esta
desarrollada con **Java 17**, **Spring Boot 4.1.1** y **Maven**; persiste los
datos en PostgreSQL.

## Funcionalidades

- Registro e inicio de sesion de pacientes y terapistas, con tokens JWT.
- Consulta de disponibilidad, reserva, cancelacion e historial de citas.
- Administracion de medicos y configuraciones de agenda.
- Consultas de historial de pacientes y exportacion de citas e informes CSV.
- Validacion de solicitudes y autorizacion por roles.

## Requisitos

- JDK 17.
- PostgreSQL en ejecucion.
- No es necesario instalar Maven: el repositorio incluye Maven Wrapper.

## Configuracion

La aplicacion espera una base de datos PostgreSQL. La configuracion predeterminada
apunta a `jdbc:postgresql://localhost:5432/piedrazul` con el usuario `postgres`.
Crea esa base de datos o cambia `DB_URL` para usar otra. Configura tambien estas
variables antes de iniciar la aplicacion:

| Variable | Descripcion |
| --- | --- |
| `DB_URL` | URL JDBC de PostgreSQL. Por defecto: `jdbc:postgresql://localhost:5432/piedrazul`. |
| `DB_USERNAME` | Usuario de la base de datos. Por defecto: `postgres`. |
| `DB_PASSWORD` | Contrasena de la base de datos. Debe estar definida. |
| `JWT_SECRET` | Secreto para firmar tokens JWT; usa un valor aleatorio de al menos 32 bytes. |
| `APP_CORS_ALLOWED_ORIGIN` | Origen permitido para el frontend. Por defecto: `http://localhost:4200`. |

En PowerShell, por ejemplo:

```powershell
$env:DB_PASSWORD = "tu-contrasena-local"
$env:JWT_SECRET = "reemplaza-con-un-secreto-aleatorio-de-32-bytes-o-mas"
```

Spring Boot usa `spring.jpa.hibernate.ddl-auto=update` en la configuracion actual
para actualizar el esquema al iniciar. El registro de SQL tambien esta activado;
revisa estas opciones antes de desplegar en produccion.

## Ejecutar

Desde la raiz del repositorio:

```powershell
.\mvnw.cmd spring-boot:run
```

En macOS o Linux:

```bash
./mvnw spring-boot:run
```

La API queda disponible en `http://localhost:8080`.

## Probar

Ejecuta la suite de pruebas con:

```powershell
.\mvnw.cmd test
```

En macOS o Linux, usa `./mvnw test`.

## Rutas principales

Las rutas estan bajo el prefijo `/api`. Las solicitudes protegidas deben incluir
el token de acceso en la cabecera `Authorization: Bearer <token>`.

| Area | Rutas destacadas |
| --- | --- |
| Autenticacion | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/register-therapist` |
| Citas | `GET /api/citas/disponibles`, `POST /api/citas/agendar`, `GET /api/citas/mis-citas`, `PUT /api/citas/{id}/cancelar` |
| Medicos | `GET/POST /api/admin/doctors`, `GET/POST /api/doctores` |
| Agenda | `PUT /api/admin/schedule-config`, `GET /api/admin/schedule-config/{doctorId}` |
| Perfil e historial medico | `GET /api/medico/perfil`, `GET /api/medico/historial`, `GET /api/medico/citas/exportar` |
| Informes | `GET /api/reportes/citas-por-mes` |

Los endpoints de listado, historial y exportacion aceptan parametros de consulta
segun el caso, como `fecha`, `medicoId`, `estado` o `anio`.

## Estructura del codigo

- `citas`: citas, disponibilidad, historial, exportacion y reportes.
- `iam`: autenticacion, usuarios, roles y validacion de tokens.
- `scheduling`: medicos y configuracion de agendas.
- `config`: configuracion web, CORS e interceptores de autorizacion.

El punto de entrada de Spring Boot es `PiedrazulApplication`.
