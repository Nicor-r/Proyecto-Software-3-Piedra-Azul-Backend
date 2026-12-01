# Piedra Azul Backend

API REST para la gestion de citas medicas de Piedra Azul. Esta aplicacion esta
desarrollada con **Java 17**, **Spring Boot 4.1.1** y **Maven**; persiste los
perfiles y las citas en PostgreSQL, y utiliza **Keycloak** para la gestion de
identidades.

## Funcionalidades

- Registro de pacientes y terapistas en Keycloak e inicio de sesion con tokens JWT.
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
| `APP_KEYCLOAK_ADMIN_URL` | URL base de Keycloak, por ejemplo `http://localhost:8180`. Es obligatoria. |
| `APP_KEYCLOAK_REALM` | Realm de Piedra Azul. Es obligatorio. |
| `APP_KEYCLOAK_ADMIN_CLIENT_ID` | ID del cliente confidencial usado por el backend. Es obligatorio. |
| `APP_KEYCLOAK_ADMIN_CLIENT_SECRET` | Secreto del cliente de servicio de Keycloak. Es obligatorio. |
| `APP_KEYCLOAK_ISSUER` | Emisor esperado para tokens firmados por Keycloak. Opcional; si se configura, debe coincidir con el claim `iss`. |
| `APP_KEYCLOAK_JWKS_URL` | URL JWKS para validar tokens de Keycloak. Por defecto: `http://localhost:8180/realms/piedrazul/protocol/openid-connect/certs`. |

En PowerShell, por ejemplo:

```powershell
$env:DB_PASSWORD = "tu-contrasena-local"
$env:JWT_SECRET = "reemplaza-con-un-secreto-aleatorio-de-32-bytes-o-mas"
$env:APP_KEYCLOAK_ADMIN_URL = "http://localhost:8180"
$env:APP_KEYCLOAK_REALM = "piedrazul"
$env:APP_KEYCLOAK_ADMIN_CLIENT_ID = "piedrazul-backend"
$env:APP_KEYCLOAK_ADMIN_CLIENT_SECRET = "secreto-del-cliente"
```

El realm debe existir en Keycloak, junto con los roles utilizados por la
aplicacion (`PATIENT`, `THERAPIST`, `MEDICO`, `AGENDADOR` y `ADMIN`). El cliente
confidencial del backend necesita permisos de servicio para crear usuarios y
asignar roles del realm. El registro crea la cuenta en Keycloak y guarda el
perfil en PostgreSQL.

Spring Boot usa `spring.jpa.hibernate.ddl-auto=update` para actualizar el
esquema al iniciar. Antes de desplegar en produccion, revisa esta opcion y
configura secretos y endpoints de Keycloak mediante un gestor seguro.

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
| Listado administrativo de citas | `GET /api/citas`, `GET /api/citas/exportar-agendador` |
| Medicos | `GET/POST /api/admin/doctors`, `GET/POST /api/doctores` |
| Agenda | `PUT /api/admin/schedule-config`, `GET /api/admin/schedule-config/{doctorId}` |
| Perfil e historial medico | `GET /api/medico/perfil`, `GET /api/medico/historial`, `GET /api/medico/citas/exportar` |
| Informes | `GET /api/reportes/citas-por-mes` |

Los endpoints de listado, historial y exportacion aceptan parametros de consulta
segun el caso, como `fecha`, `medicoId`, `estado` o `anio`.
El listado completo `GET /api/citas` y su exportacion para agendadores requieren
un token con rol `AGENDADOR` o `ADMIN`. `GET /api/citas/exportar` requiere el rol
`THERAPIST` o `ADMIN`.

## Estructura del codigo

- `citas`: citas, disponibilidad, historial, exportacion y reportes.
- `iam`: autenticacion, usuarios, roles y validacion de tokens.
- `scheduling`: medicos y configuracion de agendas.
- `config`: configuracion web, CORS e interceptores de autorizacion.

El punto de entrada de Spring Boot es `PiedrazulApplication`.
