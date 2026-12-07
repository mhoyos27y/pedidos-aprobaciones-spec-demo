---

description: "Lista de tareas de la feature 001: registro y aprobación de pedidos"
---

# Tasks: Registro y aprobación de pedidos

**Input**: Documentos de diseño en `specs/001-registro-aprobacion-pedidos/`

**Prerequisites**: plan.md, spec.md (Approved), research.md (R1–R19), data-model.md, contracts/ → `api/openapi/pedidos-v1.yaml`, quickstart.md

**Tests**: OBLIGATORIAS (Constitución, Principio II; TDD no negociable).
- En cada historia, las tareas de prueba tienen IDs menores que las de implementación.
- Cada prueba DEBE fallar antes de implementar (Red → Green → Refactor).
- Nombres `given_when_then` con `@DisplayName` en español que cite la regla o el escenario
  (p. ej. "RN-05: un total de 5 000.00 requiere solo Jefe").

**Organization**: tareas agrupadas por historia de usuario. El contrato completo ya existe
(`api/openapi/pedidos-v1.yaml`, definido en el plan, Principio I). Cada historia empieza
revisando las operaciones que usa.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: puede ejecutarse en paralelo (archivos distintos, sin dependencias pendientes)
- **[Story]**: historia a la que pertenece (US1…US6)

## Path Conventions

Abreviaturas usadas en las descripciones:
- `M/` = `src/main/java/pe/pedidosaprobaciones/`
- `T/` = `src/test/java/pe/pedidosaprobaciones/`
- `R/` = `src/main/resources/`

Rutas de cada capa:
- Dominio: `M/pedidos/domain/{model,exception}/`
- Aplicación: `M/pedidos/application/{port/in,port/out,usecase}/`
- Infraestructura: `M/pedidos/infrastructure/adapter/{in/rest,out/persistence,out/organigrama}/`
- Paquete técnico: `M/shared/infrastructure/{security,web,config}/`
- Versiones: solo en `gradle/libs.versions.toml`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: inicializar el proyecto, el build y el pipeline.

- [X] T001 Crear `settings.gradle.kts`, `build.gradle.kts`, Gradle Wrapper (`gradlew`, `gradle/wrapper/`) y `gradle/libs.versions.toml` con toolchain Java 25 y Spring Boot 4.x (Web MVC, Validation, Data JPA, Security OAuth2 Resource Server, Actuator, Flyway, PostgreSQL, Testcontainers, ArchUnit, `spring-security-test`, `swagger-request-validator-mockmvc`); sin versiones literales en `*.gradle.kts`; clase `M/PedidosAprobacionesApplication.java`
- [X] T002 Configurar `openapi-generator` en `build.gradle.kts`. Opciones de R5:
  - `inputSpec` = `api/openapi/pedidos-v1.yaml`; salida en `build/generated/openapi`.
  - Generador `spring` con `interfaceOnly=true`, `useBeanValidation=true` y `openApiNullable=false`.
  - Paquetes `pe.pedidosaprobaciones.pedidos.infrastructure.adapter.in.rest.api` y `.model`.
  - Ejecutar `openApiGenerate` antes de `compileJava`.

  **Verificar el riesgo de R5**: que el código generado compile con Spring Boot 4 / Jakarta EE 11. Si falla, ajustar las opciones o plantillas, nunca editar el código generado.
- [X] T003 Configurar Spotless (google-java-format), Checkstyle (`config/checkstyle/checkstyle.xml`) y SpotBugs enlazados a `check` en `build.gradle.kts`, excluyendo `build/generated/`. **Verificar el riesgo de R15**: que SpotBugs funcione con el bytecode de Java 25; si no, usar Error Prone.
- [X] T004 Configurar JaCoCo en `build.gradle.kts`: `jacocoTestCoverageVerification` enlazado a `check` con "≥ 90 % en `..domain..` y `..application..`, ≥ 80 % global", excluyendo el código generado
- [X] T005 Configurar en `build.gradle.kts` la tarea `performanceTest`, que solo ejecuta `@Tag("rendimiento")`, y excluir esa etiqueta de `test`
- [X] T006 [P] Crear `.spectral.yaml` (extends `spectral:oas`) y dejar `api/openapi/pedidos-v1.yaml` sin errores de lint
- [X] T007 [P] Crear `.github/workflows/ci.yml` con estos jobs (R16):
  - `./gradlew build`;
  - Spectral;
  - `oasdiff breaking` contra `api/openapi/pedidos-v1.yaml` de `main`;
  - `trivy fs` y `trivy image`, que fallan con severidad HIGH/CRITICAL;
  - gitleaks;
  - job aparte `./gradlew performanceTest`;
  - validación de Conventional Commits en los commits del PR o del push, sin contar los merges (Principio VIII);
  - `.gitleaks.toml` con allowlist solo para `docker/keycloak/realm-pedidos.json` (datos de desarrollo local, no secretos).
- [X] T008 [P] Actualizar `.gitignore` para `build/`, `.gradle/` y archivos del IDE

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: base técnica y de dominio compartida por todas las historias.

**⚠️ CRITICAL**: ninguna historia puede empezar hasta completar esta fase.

### Pruebas de la base (escribir PRIMERO y verificar que FALLAN) ⚠️

- [X] T009 [P] Pruebas ArchUnit en `T/architecture/ArquitecturaHexagonalTest.java` (R15). Deben fallar si:
  - `..domain..` importa `org.springframework..`, `jakarta.persistence..`, `com.fasterxml.jackson..` o `tools.jackson..`;
  - `..application..` depende de `..infrastructure..`;
  - una clase `@Entity` se referencia fuera de `..infrastructure..persistence..`;
  - un `*Service` de `usecase` no implementa exactamente un puerto de `port.in`;
  - hay campos `double`/`float` en el dominio, o se usa `LocalDateTime`/`java.util.Date`.
- [X] T010 [P] Pruebas unitarias de los value objects base en `T/pedidos/domain/model/DineroTest.java` y `T/pedidos/domain/model/UsuarioIdTest.java`:
  - `Dinero` tiene escala 2, moneda `PEN` y suma exacta;
  - `UsuarioId` no admite valor vacío.
- [X] T011 [P] Pruebas de `T/shared/infrastructure/web/ProblemDetailExceptionHandlerTest.java`: cada `CodigoError` se traduce al estado HTTP de R6, con `application/problem+json`, `type` = `urn:pedidosaprobaciones:problema:{CODIGO}` y las propiedades `codigo` y `correlationId`. Estados:
  - 400: datos de la solicitud;
  - 403: `ROL_NO_AUTORIZADO`, `PEDIDO_NO_PERTENECE_AL_USUARIO`, `APROBACION_AUTOAPROBACION_PROHIBIDA`, `APROBADOR_NO_ASIGNADO`;
  - 404: `PEDIDO_NO_ENCONTRADO`;
  - 409: `PEDIDO_NO_EDITABLE`, `PEDIDO_TRANSICION_INVALIDA`, `APROBACION_NIVEL_NO_HABILITADO`, `PEDIDO_MODIFICADO_CONCURRENTEMENTE`, `IDEMPOTENCIA_CONFLICTO`;
  - 422: `RUTA_APROBACION_INCOMPLETA`;
  - 428: `PRECONDICION_REQUERIDA`;
  - 401: `NO_AUTENTICADO`;
  - 500: `ERROR_INTERNO`.

  Casos adicionales:
  - un JSON mal formado devuelve 400 `SOLICITUD_INVALIDA`;
  - un valor no entero en `lineas[i].cantidad` devuelve 400 `LINEA_DATOS_INVALIDOS`;
  - un `OptimisticLockingFailureException` devuelve 409 `PEDIDO_MODIFICADO_CONCURRENTEMENTE`.
- [X] T012 [P] Pruebas de seguridad y trazabilidad en `T/shared/infrastructure/security/SeguridadBordeTest.java` y `T/shared/infrastructure/web/CorrelationIdFilterTest.java`:
  - sin token → 401 con Problem Details;
  - rol insuficiente → 403 `ROL_NO_AUTORIZADO`;
  - el claim configurable `app.security.roles-claim` se traduce a `Rol`;
  - se propaga o genera `X-Correlation-Id` en la respuesta y en el MDC;
  - una petición con token, motivo y comentario no deja en los logs (capturados con `OutputCaptureExtension`) el token, la cabecera `Authorization`, el motivo ni el comentario;
  - `T/shared/infrastructure/web/IfMatchSupportTest.java`: el `ETag` de un pedido con versión 3 es `"3"` (con comillas, ETag fuerte); `If-Match: "3"` y `If-Match: 3` se aceptan como versión 3; `If-Match: W/"3"`, `*` o un valor no numérico → 400 `SOLICITUD_INVALIDA`; sin cabecera → 428 `PRECONDICION_REQUERIDA`.
- [X] T013 [P] Soporte de pruebas:
  - `T/support/PostgresTestcontainersConfig.java` (PostgreSQL 16 real, sin H2, `@ServiceConnection`);
  - `T/support/JwtTestSupport.java`, con `jwt()` y helpers por rol;
  - `T/contract/OpenApiContractSupport.java`, con `swagger-request-validator-mockmvc` apuntando a `api/openapi/pedidos-v1.yaml`;
  - `PostgresTestcontainersConfig` crea `DB_APP_USER` con un script de inicialización: Flyway migra con el usuario propietario y la aplicación se conecta con `DB_APP_USER`;
  - `T/support/SiembraDatosSupport.java`: `JdbcTemplate` conectado con `DB_MIGRATION_USER` (propietario), solo para preparar datos de prueba en `organigrama` y `pedidos` (insertar o cambiar usuarios, superiores, roles de aprobación y pedidos masivos). La aplicación bajo prueba sigue conectada con `DB_APP_USER`.

  **Verificar el riesgo de R14**: el soporte de OpenAPI 3.1. Si falla, simplificar las construcciones 3.1 del contrato sin cambiar su significado.

### Implementación de la base

- [X] T014 [P] Crear el modelo de dominio base en `M/pedidos/domain/model/`:
  - records `UsuarioId` y `Actor(UsuarioId id, Set<Rol> roles)`;
  - `Dinero(BigDecimal monto, Moneda moneda)`, con escala 2 y sin `double`;
  - enums `Moneda {PEN}`, `Rol {SOLICITANTE, APROBADOR, AUDITOR, ADMINISTRADOR}`, `EstadoPedido {BORRADOR, ENVIADO, EN_APROBACION, APROBADO, RECHAZADO, CANCELADO}` (con `esFinal()` verdadero para APROBADO, RECHAZADO y CANCELADO), `NivelAprobacion {JEFE(1), GERENTE(2)}`, `AccionPedido {REGISTRAR, MODIFICAR, ENVIAR, DETERMINAR_RUTA, APROBAR, RECHAZAR, ANULAR}` y `Decision {APROBADO, RECHAZADO}`.

  En `M/pedidos/domain/exception/`: `CodigoError` con los 21 códigos del contrato y la excepción sellada `ReglaNegocioException(CodigoError, String detalle)`.
- [X] T015 Crear la configuración y las migraciones base:
  - Configuración: `R/application.yml` (datasource por variables de entorno, `spring.jpa.hibernate.ddl-auto: validate`, `spring.threads.virtual.enabled: true`), `R/application-local.yml`, `R/application-test.yml` y `R/application-prod.yml`.
  - `R/db/migration/V1__esquema_pedidos.sql`, en el esquema `pedidos`:
    - `pedido`, `linea_pedido`, `aprobacion` y `solicitud_registro`, con las columnas, CHECK e índices de data-model.md §4: `numero` único; `numeric(9,2)`; "cantidad 1..9999"; "precio_unitario > 0"; "monto_total <= 50000.00"; índice parcial `(aprobador_pendiente_id, fecha_envio) WHERE estado = 'EN_APROBACION'`; `(creador_id, fecha_registro DESC)`; `(creador_id, estado, fecha_registro DESC)`; único `(usuario_id, clave)`;
    - la secuencia `numero_pedido_seq`.
  - `R/db/migration/V2__esquema_organigrama.sql`: esquema `organigrama` con `usuario(id, nombre, superior_id)` y `usuario_rol_aprobacion(usuario_id, rol CHECK IN ('JEFE','GERENTE'))`, más `GRANT SELECT` al usuario de la aplicación (placeholder Flyway `${app_user}`).
  - `R/db/migration/V3__auditoria_inmutable.sql`: tabla `pedidos.registro_auditoria` con `id identity`, `detalle jsonb` y el índice `(pedido_id, instante, id)`; `REVOKE UPDATE, DELETE` para `${app_user}`; trigger `BEFORE UPDATE OR DELETE` que lanza una excepción (R12).
  - Usuarios de BD: Flyway ejecuta las migraciones con el usuario propietario (`DB_MIGRATION_USER`) mediante `spring.flyway.user`/`password`, y la aplicación se conecta con `DB_APP_USER`, que solo tiene DML sobre el esquema `pedidos` (sin `UPDATE`/`DELETE` en `registro_auditoria`) y `SELECT` sobre `organigrama`. El placeholder `${app_user}` toma el valor de `DB_APP_USER`.
- [X] T016 [P] Crear la seguridad de borde en `M/shared/infrastructure/security/`:
  - `SecurityConfig.java`: Resource Server JWT y estas reglas por método y ruta (R4):
    - `POST /api/v1/pedidos`, `PUT /api/v1/pedidos/*`, `POST …/envio` y `POST …/anulacion` exigen SOLICITANTE;
    - `POST …/aprobacion`, `POST …/rechazo` y `GET /api/v1/bandeja` exigen APROBADOR;
    - `GET /api/v1/pedidos` exige SOLICITANTE;
    - `GET /api/v1/pedidos/*` y `GET …/historial` admiten SOLICITANTE, APROBADOR o AUDITOR;
    - el Actuator de salud es público.
  - `RolesClaimConverter.java`: lee el claim `app.security.roles-claim`.
  - `ProblemDetailAuthenticationEntryPoint.java` y `ProblemDetailAccessDeniedHandler.java`: devuelven Problem Details, este último con `ROL_NO_AUTORIZADO`.
  - `ActorResolver.java`: convierte un `Jwt` en `Actor`, con `sub` como `UsuarioId`.
- [X] T017 [P] Crear `M/shared/infrastructure/web/ProblemDetailExceptionHandler.java` (`@RestControllerAdvice`) con la traducción de T011, incluido el detalle por campo en `errores[]`
- [X] T018 [P] Crear `M/shared/infrastructure/web/CorrelationIdFilter.java` y `M/shared/infrastructure/web/IfMatchSupport.java`:
  - `IfMatchSupport` parsea `If-Match`; si falta, lanza `PRECONDICION_REQUERIDA`.
  - `IfMatchSupport` genera el `ETag` como `"{version}"` (ETag fuerte, con comillas); el campo `version` de `Pedido`, `PedidoResumen` e `ItemBandeja` lleva exactamente esa misma cadena; al leer `If-Match` acepta el valor con o sin comillas (T012).
- [X] T019 Configurar la observabilidad en `R/application.yml` (R17):
  - logs estructurados `logging.structured.format.console: logstash`;
  - `correlationId` en el MDC;
  - Actuator `health`, `readiness` y `liveness`;
  - Micrometer Tracing con bridge OpenTelemetry y exportador OTLP por variable de entorno.

  Además, crear `M/shared/infrastructure/config/ClockConfig.java` con un bean `Clock` en UTC.
- [X] T020 [P] Crear `Dockerfile` (multi-stage, imagen base mínima, `USER` no root, `HEALTHCHECK` contra `/actuator/health/readiness`), `docker-compose.yml` (app, `postgres:16`, Keycloak en el puerto 8081 con importación de realm) y `docker/keycloak/realm-pedidos.json`:
  - realm `pedidos` con el cliente público `pedidos-local` (direct grant) y el claim de roles;
  - usuarios con `id` fijo y contraseña `local`:
    - `ana` SOLICITANTE;
    - `luis` APROBADOR;
    - `carla` APROBADOR y SOLICITANTE;
    - `marta` APROBADOR;
    - `sofia` AUDITOR;
    - `pedro` SOLICITANTE.
  - `docker/postgres/init/` crea los usuarios `DB_MIGRATION_USER` y `DB_APP_USER`.
  - Las contraseñas del realm son datos de desarrollo local, no secretos: se documenta en un comentario de `docker-compose.yml` y no se usan en ningún otro perfil.
- [X] T021 Crear `R/db/seed/local/R__organigrama_local.sql` y activarlo solo en `R/application-local.yml` (`spring.flyway.locations`). Organigrama, con los mismos ids del realm:
  - `ana` → `luis`;
  - `carla` (JEFE) → `luis`;
  - `luis` (JEFE) → `marta`;
  - `marta` (GERENTE), en la cima;
  - `sofia` y `pedro`, sin superior.

**Checkpoint**: `./gradlew build` en verde con las pruebas de la base; `docker compose up` saludable.

---

## Phase 3: User Story 1 - Registrar y enviar un pedido (Priority: P1) 🎯 MVP

**Goal**: el Solicitante registra un pedido en BORRADOR (de forma idempotente), lo modifica y lo
envía. Al enviarlo se fijan la ruta y los aprobadores según el organigrama.

**Independent Test**: `ana` registra un pedido de dos líneas, modifica una línea y lo envía. El
pedido queda `EN_APROBACION`, pendiente del JEFE `luis`, con su total y sin poder editarse
(US1-1…US1-11).

### Contrato de la US1 (API First) ⚠️

- [ ] T022 [US1] Revisar `registrarPedido`, `modificarPedido` y `enviarPedido` en `api/openapi/pedidos-v1.yaml` frente a los escenarios US1-1…US1-11; regenerar (`./gradlew openApiGenerate`) y dejar Spectral en verde

### Tests de la US1 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T023 [P] [US1] Pruebas unitarias en `T/pedidos/domain/model/LineaPedidoValoresTest.java` (RN-12):
  - `DescripcionLinea`: "3–200 caracteres medidos sin espacios al inicio ni al final; solo espacios = vacía". 2 y 201 se rechazan con `LINEA_DATOS_INVALIDOS`; 3 y 200 se aceptan.
  - `Cantidad`: "1–9 999". 0 y 10 000 se rechazan; 1 y 9 999 se aceptan.
  - `PrecioUnitario`: "> 0, escala ≤ 2 tras `stripTrailingZeros`, sin redondeo". 0 y negativo devuelven `LINEA_DATOS_INVALIDOS`; 10.500 se acepta como 10.50; 10.555 devuelve `PRECIO_DECIMALES_EXCEDIDOS`.
  - `subtotal` = cantidad × precio, exacto.
- [ ] T024 [P] [US1] Pruebas unitarias en `T/pedidos/domain/model/PedidoRegistroTest.java`:
  - registrar:
    - con 1 y con 50 líneas → BORRADOR, creador asignado, total = Σ subtotales;
    - con 0 y con 51 líneas → `PEDIDO_CANTIDAD_LINEAS_INVALIDA`;
    - total de 50 000.00 se acepta; 50 000.01 → `PEDIDO_MONTO_MAXIMO_EXCEDIDO` (RN-13);
    - sin rol SOLICITANTE → `ROL_NO_AUTORIZADO`;
    - produce la entrada `REGISTRAR`.
  - modificar:
    - recalcula el total;
    - fuera de BORRADOR → `PEDIDO_NO_EDITABLE`;
    - por un usuario que no es el creador → `PEDIDO_NO_PERTENECE_AL_USUARIO`;
    - eliminar la única línea → `PEDIDO_CANTIDAD_LINEAS_INVALIDA`;
    - agregar la línea 51 → `PEDIDO_CANTIDAD_LINEAS_INVALIDA`;
    - produce la entrada `MODIFICAR` con las líneas y el total antes y después (FR-017).
- [ ] T025 [P] [US1] Pruebas unitarias en `T/pedidos/domain/model/PoliticaAprobacionTest.java` (RN-05, RN-07, RN-11):
  - `nivelesRequeridos`: 5 000.00 → `[JEFE]`; 5 000.01 → `[JEFE, GERENTE]`.
  - `asignar`:
    - asigna el primer Jefe de la línea, sin contar al Solicitante;
    - si el jefe directo tiene rol Gerente, asigna el siguiente Jefe hacia arriba (US1-11);
    - asigna el primer Gerente por encima de ese Jefe;
    - un creador con rol Jefe pasa al siguiente Jefe (US2-5);
    - sin Jefe → `RUTA_APROBACION_INCOMPLETA`;
    - sin Gerente por encima del Jefe cuando se requiere → `RUTA_APROBACION_INCOMPLETA`;
    - un Gerente nunca queda asignado al nivel Jefe.
- [ ] T026 [P] [US1] Pruebas unitarias en `T/pedidos/domain/model/PedidoEnvioTest.java` (FR-006, FR-007, RN-04):
  - si RN-01, RN-11, RN-12 o RN-13 fallan, el pedido sigue en BORRADOR sin entrada `ENVIAR`;
  - si todas se cumplen:
    - `BORRADOR → ENVIADO → EN_APROBACION`;
    - `nivelPendiente` = JEFE y `aprobadorPendiente` asignado;
    - entradas `ENVIAR` (del actor) y `DETERMINAR_RUTA` (actor `SISTEMA`);
    - `fechaEnvio` fijada;
  - enviar fuera de BORRADOR → `PEDIDO_TRANSICION_INVALIDA`;
  - un usuario que no es el creador → `PEDIDO_NO_PERTENECE_AL_USUARIO`;
  - el `FlujoAprobacion` no cambia después del envío.
- [ ] T027 [P] [US1] Crear fakes en memoria en `T/pedidos/application/fakes/`: `InMemoryPedidoRepositoryAdapter.java` (con control de versión), `InMemoryHistorialPedidoAdapter.java`, `InMemoryNumeroPedidoAdapter.java`, `InMemorySolicitudRegistroAdapter.java` e `InMemoryOrganigramaAdapter.java`
- [ ] T028 [P] [US1] Pruebas de casos de uso, con `Clock` fijo y fakes de T027:
  - `T/pedidos/application/usecase/RegistrarPedidoServiceTest.java`:
    - rol SOLICITANTE en el caso de uso;
    - misma `Idempotency-Key` con el mismo contenido → mismo pedido, sin crear otro;
    - misma clave con contenido distinto → `IDEMPOTENCIA_CONFLICTO`;
    - claves distintas con datos iguales → dos pedidos (FR-005);
    - se guarda el historial.
  - `ModificarPedidoServiceTest.java`: una versión esperada distinta de la actual → `PEDIDO_MODIFICADO_CONCURRENTEMENTE`.
  - `EnviarPedidoServiceTest.java`: consulta `OrganigramaPort` y guarda el pedido y el historial en la misma operación.
- [ ] T029 [P] [US1] Pruebas de integración de adaptadores con Testcontainers. Los datos de organigrama se siembran con `SiembraDatosSupport` (T013):
  - `T/pedidos/infrastructure/persistence/PedidoPersistenceAdapterIT.java`: ida y vuelta del agregado con líneas y flujo; conflicto de `@Version` con dos guardados concurrentes.
  - `NumeroPedidoSequenceAdapterIT.java`: formato `PED-{yyyy}-{nnnnnn}`.
  - `SolicitudRegistroPersistenceAdapterIT.java`: carrera sobre la clave única `(usuario_id, clave)`.
  - `RegistroAuditoriaInmutableIT.java`: con la conexión de `DB_APP_USER`, `UPDATE` y `DELETE` reciben "permission denied"; con el usuario propietario, los rechaza el trigger.
  - `T/pedidos/infrastructure/organigrama/OrganigramaJdbcAdapterIT.java`: línea ascendente ordenada desde el superior inmediato, con sus roles; un ciclo en los datos no provoca un bucle infinito; `DB_APP_USER` no puede escribir en el esquema `organigrama`.
- [ ] T030 [P] [US1] Pruebas de aceptación API en `T/pedidos/api/RegistroEnvioApiIT.java`. Cada intercambio se valida contra el contrato (T013). Casos:
  - US1-1…US1-11;
  - 201 con `Location` y `ETag`;
  - reintento con la misma `Idempotency-Key` → mismo `numero`;
  - `PUT` y `envio` sin `If-Match` → 428;
  - `If-Match` desactualizado → 409 `PEDIDO_MODIFICADO_CONCURRENTEMENTE`;
  - `pedro` sin Jefe → 422 `RUTA_APROBACION_INCOMPLETA` y sigue en BORRADOR;
  - Auditor que registra → 403 `ROL_NO_AUTORIZADO`;
  - 401 sin token en las tres operaciones;
  - SC-001: registrar y enviar usando solo la respuesta de registrar (campo `version` como `If-Match`), sin GET intermedio;
  - RN-04: después del envío se cambia el superior de `ana` en la réplica con `SiembraDatosSupport`; el pedido sigue asignado a `luis` y la bandeja de `luis` lo muestra.

### Implementation for User Story 1

- [ ] T031 [P] [US1] Crear value objects en `M/pedidos/domain/model/`:
  - `DescripcionLinea`, `Cantidad` y `PrecioUnitario`, con las reglas de T023;
  - `NumeroPedido`, formato `PED-\d{4}-\d{6,}`;
  - `ClaveIdempotencia`, de 1 a 100 caracteres;
  - `LineaPedido(posicion, descripcion, cantidad, precioUnitario)` con `subtotal()`;
  - `CambioLineas` e `InstantaneaLineas`;
  - `MiembroOrganigrama(UsuarioId, String nombre, Set<NivelAprobacion>)` y `LineaJerarquica`.
- [ ] T032 [US1] Crear `M/pedidos/domain/model/PoliticaAprobacion.java` (`UMBRAL_GERENTE = 5000.00`, `MONTO_MAXIMO = 50000.00`; `nivelesRequeridos` y `asignar` según T025) y `M/pedidos/domain/model/FlujoAprobacion.java` (`NivelAsignado`, `nivelPendiente()`, `aprobadorPendiente()`; fijo al enviar)
- [ ] T033 [US1] Crear `M/pedidos/domain/model/Pedido.java` (raíz) y `M/pedidos/domain/model/RegistroAuditoria.java`:
  - fábrica `registrar` y métodos `modificar` y `enviar`, con las precondiciones y efectos de data-model.md §2;
  - cada método devuelve sus `RegistroAuditoria`;
  - `version` incluida.

  Depende de T031 y T032.
- [ ] T034 [US1] Crear puertos:
  - entrada en `M/pedidos/application/port/in/`: `RegistrarPedidoUseCase`, `ModificarPedidoUseCase` y `EnviarPedidoUseCase`, con los records de comando `RegistrarPedidoCommand(Actor, ClaveIdempotencia, List<LineaCommand>)`, `ModificarPedidoCommand(Actor, NumeroPedido, long versionEsperada, List<LineaCommand>)` y `EnviarPedidoCommand(Actor, NumeroPedido, long versionEsperada)`;
  - salida en `M/pedidos/application/port/out/`: `PedidoRepositoryPort`, `HistorialPedidoPort`, `NumeroPedidoPort`, `SolicitudRegistroPort` y `OrganigramaPort`.
- [ ] T035 [US1] Crear en `M/pedidos/application/usecase/`, con `@Transactional`, `RegistrarPedidoService`, `ModificarPedidoService` y `EnviarPedidoService`:
  - una clase por caso de uso;
  - comprueban el rol del `Actor`;
  - comparan la versión esperada;
  - guardan el pedido y el historial en la misma transacción.
- [ ] T036 [P] [US1] Crear la persistencia JPA en `M/pedidos/infrastructure/adapter/out/persistence/`:
  - entidades `PedidoJpaEntity` (`@Version`), `LineaPedidoJpaEntity`, `AprobacionJpaEntity`, `RegistroAuditoriaJpaEntity` (`detalle` jsonb) y `SolicitudRegistroJpaEntity`;
  - sus `*JpaRepository`;
  - `PedidoPersistenceMapper` explícito; actualiza `nivel_pendiente` y `aprobador_pendiente_id` en cada guardado (R13).
- [ ] T037 [US1] Crear en `M/pedidos/infrastructure/adapter/out/persistence/` los adaptadores `PedidoPersistenceAdapter`, `HistorialPersistenceAdapter` (solo inserción), `NumeroPedidoSequenceAdapter` y `SolicitudRegistroPersistenceAdapter`. Este último guarda el hash SHA-256 del contenido y la respuesta, y resuelve la carrera releyendo la fila (R9).
- [ ] T038 [P] [US1] Crear `M/pedidos/infrastructure/adapter/out/organigrama/OrganigramaJdbcAdapter.java`: `WITH RECURSIVE … CYCLE` sobre `organigrama.usuario` y `usuario_rol_aprobacion`, que devuelve la `LineaJerarquica` (R3)
- [ ] T039 [US1] Crear `M/pedidos/infrastructure/adapter/in/rest/PedidosController.java`, que implementa la interfaz generada para `registrarPedido`, `modificarPedido` y `enviarPedido`, y `PedidoRestMapper.java` (DTO ↔ comando/dominio). Debe:
  - devolver `Location` y `ETag`;
  - leer `If-Match` con `IfMatchSupport`;
  - obtener el `Actor` con `ActorResolver`.
- [ ] T040 [US1] Refactor con las pruebas de la US1 y de la base en verde

**Checkpoint**: la US1 funciona de forma independiente (MVP); el recorrido de registro y envío del quickstart pasa.

---

## Phase 4: User Story 2 - Aprobar o rechazar como Jefe (Priority: P2)

**Goal**: el Jefe asignado ve su bandeja y aprueba (con comentario opcional) o rechaza (con
motivo) los pedidos pendientes de su nivel.

**Independent Test**: un pedido de S/ 1 200.00 aparece en la bandeja de `luis`; al aprobarlo
queda APROBADO. Otro pedido, rechazado con motivo, queda RECHAZADO (US2-1…US2-6, US2-8).

### Contrato de la US2 (API First) ⚠️

- [ ] T041 [US2] Revisar `aprobarPedido`, `rechazarPedido` y `consultarBandeja` en `api/openapi/pedidos-v1.yaml` frente a US2-1…US2-8; regenerar y dejar Spectral en verde

### Tests de la US2 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T042 [P] [US2] Pruebas unitarias en `T/pedidos/domain/model/TextosDecisionTest.java` (RN-09):
  - `Motivo`:
    - nulo o solo espacios → `MOTIVO_REQUERIDO`;
    - 9 y 501 caracteres sin espacios al inicio ni al final → `TEXTO_LONGITUD_INVALIDA`;
    - 10 y 500 se aceptan.
  - `Comentario`: opcional; 500 se acepta; 501 → `TEXTO_LONGITUD_INVALIDA`.
- [ ] T043 [P] [US2] Pruebas unitarias en `T/pedidos/domain/model/PedidoDecisionJefeTest.java`:
  - aprobar con 1 200.00 → APROBADO, con el comentario en la entrada `APROBAR`;
  - aprobar con 8 000.00 → sigue EN_APROBACION, pendiente de GERENTE;
  - rechazar con motivo válido → RECHAZADO, entrada `RECHAZAR`;
  - precedencia de R7:
    - estado final → `PEDIDO_TRANSICION_INVALIDA`;
    - creador → `APROBACION_AUTOAPROBACION_PROHIBIDA`;
    - Jefe no asignado → `APROBADOR_NO_ASIGNADO`;
  - sin rol APROBADOR → `ROL_NO_AUTORIZADO`.
- [ ] T044 [P] [US2] Pruebas de casos de uso en `T/pedidos/application/usecase/`:
  - `AprobarPedidoServiceTest.java` y `RechazarPedidoServiceTest.java`: rol APROBADOR, versión esperada e historial guardado.
  - `ConsultarBandejaServiceTest.java`: solo los pedidos asignados al actor en el nivel pendiente, sin los propios.
- [ ] T045 [P] [US2] Pruebas de integración en `T/pedidos/infrastructure/persistence/BandejaQueryIT.java` y `T/pedidos/infrastructure/persistence/ConcurrenciaDecisionIT.java`. Los pedidos y el organigrama se siembran con `SiembraDatosSupport`:
  - bandeja: orden por `fecha_envio` ascendente; columnas número, solicitante (nombre de `organigrama.usuario`), fecha de envío, total y nivel; lista vacía si no hay pedidos; paginación `page`/`size` con "máximo 100";
  - concurrencia: dos aprobaciones simultáneas del mismo nivel → una prospera y la otra recibe `PEDIDO_MODIFICADO_CONCURRENTEMENTE` (SC-006).
- [ ] T046 [P] [US2] Pruebas de aceptación API en `T/pedidos/api/AprobacionJefeApiIT.java`, validadas contra el contrato:
  - US2-1…US2-6 y US2-8;
  - rechazo con motivo de 10 y de 500 caracteres aceptado;
  - `carla` intenta aprobar su propio pedido → 403 `APROBACION_AUTOAPROBACION_PROHIBIDA`, y el pedido no está en su bandeja;
  - sin `If-Match` → 428;
  - 401 sin token y 403 sin rol APROBADOR;
  - SC-002: consultar la bandeja y aprobar usando el campo `version` del item como `If-Match`, sin GET intermedio.

### Implementation for User Story 2

- [ ] T047 [P] [US2] Crear en `M/pedidos/domain/model/` los value objects `Motivo` y `Comentario` (RN-09) y la entidad `Aprobacion(nivel, aprobador, Decision, texto, instante)`
- [ ] T048 [US2] Agregar `aprobar(actor, comentario, ahora)` y `rechazar(actor, motivo, ahora)` a `M/pedidos/domain/model/Pedido.java`, con la precedencia de R7 y el registro de la `Aprobacion` en `FlujoAprobacion`
- [ ] T049 [US2] Crear en `M/pedidos/application/port/in/` `AprobarPedidoUseCase`, `RechazarPedidoUseCase` y `ConsultarBandejaUseCase`, con sus comandos o consultas (`Actor`, `NumeroPedido`, `versionEsperada`, texto o paginación), y en `M/pedidos/application/port/out/ConsultaPedidosPort.java` el método `bandeja(UsuarioId, page, size)`
- [ ] T050 [US2] Crear en `M/pedidos/application/usecase/` `AprobarPedidoService`, `RechazarPedidoService` y `ConsultarBandejaService`
- [ ] T051 [US2] Crear `M/pedidos/infrastructure/adapter/out/persistence/ConsultaPedidosJpaAdapter.java` con la proyección de la bandeja, que usa el índice parcial de R13 y hace join con `organigrama.usuario` para obtener el nombre del solicitante; cada item incluye `version` (SC-002)
- [ ] T052 [US2] Agregar `aprobarPedido` y `rechazarPedido` a `M/pedidos/infrastructure/adapter/in/rest/PedidosController.java` y crear `M/pedidos/infrastructure/adapter/in/rest/BandejaController.java` (`consultarBandeja`)
- [ ] T053 [US2] Refactor con las pruebas en verde

**Checkpoint**: las US1 y US2 funcionan; el flujo de un nivel está completo.

---

## Phase 5: User Story 3 - Aprobación de segundo nivel por Gerente (Priority: P3)

**Goal**: los pedidos de más de S/ 5 000.00 requieren al Gerente asignado después del Jefe. El
Gerente nunca actúa antes del Jefe ni en su lugar.

**Independent Test**: un pedido de S/ 8 000.00 aprobado por `luis` aparece en la bandeja de
`marta` y, al aprobarlo, queda APROBADO. Un pedido aún pendiente de Jefe no aparece en su bandeja
(US3-1…US3-9).

### Contrato de la US3 (API First) ⚠️

- [ ] T054 [US3] Revisar en `api/openapi/pedidos-v1.yaml` que `aprobarPedido`, `rechazarPedido` y `consultarBandeja` cubren el nivel GERENTE (`nivel` en `ItemBandeja`, `APROBACION_NIVEL_NO_HABILITADO` en 409); Spectral en verde

### Tests de la US3 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T055 [P] [US3] Pruebas unitarias en `T/pedidos/domain/model/PedidoDecisionGerenteTest.java`:
  - 5 000.01 aprobado por el Jefe → pendiente de GERENTE (US3-5);
  - 5 000.00 aprobado por el Jefe → APROBADO (US3-6);
  - el Gerente asignado aprueba → APROBADO;
  - el Gerente asignado rechaza → RECHAZADO, y la aprobación del Jefe se conserva en el historial;
  - el Gerente asignado actúa con el Jefe pendiente → `APROBACION_NIVEL_NO_HABILITADO` (US3-3);
  - un Gerente creador → `APROBACION_AUTOAPROBACION_PROHIBIDA` (US3-4, R7);
  - otro Gerente → `APROBADOR_NO_ASIGNADO` (US3-7);
  - un usuario solo Jefe sobre el nivel Gerente → `APROBADOR_NO_ASIGNADO` (US3-9);
  - ningún pedido de monto alto llega a APROBADO sin las dos aprobaciones (SC-005).
- [ ] T056 [P] [US3] Pruebas de integración en `T/pedidos/infrastructure/persistence/BandejaDosNivelesQueryIT.java`: un usuario Jefe y Gerente ve una sola bandeja con ambos niveles, ordenada por fecha de envío y con el `nivel` de cada pedido (US3-8). Un pedido pendiente de Jefe no aparece al Gerente. El usuario con roles JEFE y GERENTE se siembra con `SiembraDatosSupport`.
- [ ] T057 [P] [US3] Pruebas de aceptación API en `T/pedidos/api/AprobacionGerenteApiIT.java`, validadas contra el contrato: US3-1…US3-9 con `ana`, `luis` y `marta`, más la frontera 5 000.00/5 000.01; 401 sin token y 403 `ROL_NO_AUTORIZADO` sin rol APROBADOR en `aprobarPedido` y `rechazarPedido` sobre el nivel GERENTE

### Implementation for User Story 3

- [ ] T058 [US3] Completar en `M/pedidos/domain/model/Pedido.java` y `M/pedidos/domain/model/FlujoAprobacion.java` el avance al nivel GERENTE y la comprobación `APROBACION_NIVEL_NO_HABILITADO`: el actor está asignado a un nivel posterior al pendiente
- [ ] T059 [US3] Ajustar `M/pedidos/infrastructure/adapter/out/persistence/PedidoPersistenceMapper.java` y `ConsultaPedidosJpaAdapter.java` para que `aprobador_pendiente_id` y `nivel_pendiente` pasen al Gerente tras la aprobación del Jefe, y para que la bandeja combinada exponga el `nivel`
- [ ] T060 [US3] Refactor con las pruebas en verde

**Checkpoint**: las US1, US2 y US3 funcionan; el flujo de dos niveles está completo.

---

## Phase 6: User Story 4 - Anular un pedido (Priority: P4)

**Goal**: el Solicitante anula, con motivo, un pedido propio en BORRADOR o EN_APROBACION,
incluso después de la aprobación del Jefe.

**Independent Test**: `ana` anula un pedido en borrador y otro en aprobación. Ambos quedan
CANCELADO y el segundo sale de la bandeja de `luis` (US4-1…US4-5).

### Contrato de la US4 (API First) ⚠️

- [ ] T061 [US4] Revisar `anularPedido` en `api/openapi/pedidos-v1.yaml` frente a US4-1…US4-5; Spectral en verde

### Tests de la US4 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T062 [P] [US4] Pruebas unitarias en `T/pedidos/domain/model/PedidoAnulacionTest.java`:
  - anular en BORRADOR y en EN_APROBACION (también con el Jefe ya aprobado y el Gerente pendiente) → CANCELADO, sin aprobador pendiente, entrada `ANULAR` con el motivo;
  - en APROBADO, RECHAZADO o CANCELADO → `PEDIDO_TRANSICION_INVALIDA`;
  - un usuario que no es el creador → `PEDIDO_NO_PERTENECE_AL_USUARIO`;
  - motivo: 9/501 caracteres o solo espacios se rechazan; 10/500 se aceptan.
- [ ] T063 [P] [US4] Prueba de caso de uso en `T/pedidos/application/usecase/AnularPedidoServiceTest.java`: rol SOLICITANTE, versión esperada e historial guardado
- [ ] T064 [P] [US4] Pruebas de aceptación API en `T/pedidos/api/AnulacionApiIT.java`, validadas contra el contrato:
  - US4-1…US4-5;
  - el pedido anulado desaparece de la bandeja del aprobador;
  - US2-7: aprobación y anulación simultáneas → solo una prospera; la otra recibe 409 `PEDIDO_MODIFICADO_CONCURRENTEMENTE` o `PEDIDO_TRANSICION_INVALIDA`;
  - `anularPedido`: 401 sin token; 403 `ROL_NO_AUTORIZADO` con solo APROBADOR o AUDITOR; 428 sin `If-Match`.

### Implementation for User Story 4

- [ ] T065 [US4] Agregar `anular(actor, motivo, ahora)` a `M/pedidos/domain/model/Pedido.java`
- [ ] T066 [US4] Crear `M/pedidos/application/port/in/AnularPedidoUseCase.java` (comando `AnularPedidoCommand(Actor, NumeroPedido, long versionEsperada, String motivo)`) y `M/pedidos/application/usecase/AnularPedidoService.java`
- [ ] T067 [US4] Agregar `anularPedido` a `M/pedidos/infrastructure/adapter/in/rest/PedidosController.java`
- [ ] T068 [US4] Refactor con las pruebas en verde

**Checkpoint**: las US1 a US4 funcionan.

---

## Phase 7: User Story 5 - Consultar mis pedidos (Priority: P5)

**Goal**: el Solicitante lista sus pedidos (con filtro opcional por estado) y consulta el detalle
y el historial de cada uno.

**Independent Test**: `ana`, con pedidos en varios estados, ve solo los suyos, ordenados del más
reciente al más antiguo; puede filtrar por estado y abrir el detalle y el historial. Los pedidos
ajenos le dan 403 (US5-1…US5-5).

### Contrato de la US5 (API First) ⚠️

- [ ] T069 [US5] Revisar `consultarMisPedidos`, `consultarDetallePedido` y `consultarHistorialPedido` en `api/openapi/pedidos-v1.yaml` frente a US5-1…US5-5; Spectral en verde

### Tests de la US5 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T070 [P] [US5] Pruebas unitarias en `T/pedidos/domain/model/PedidoConsultaSolicitanteTest.java`: `puedeConsultar` es verdadero para el creador y falso para otro Solicitante
- [ ] T071 [P] [US5] Pruebas de casos de uso en `T/pedidos/application/usecase/`:
  - `ConsultarMisPedidosServiceTest.java`: solo los del actor, con el filtro de estado;
  - `ConsultarDetallePedidoServiceTest.java` y `ConsultarHistorialPedidoServiceTest.java`: pedido ajeno → `PEDIDO_NO_PERTENECE_AL_USUARIO`; inexistente → `PEDIDO_NO_ENCONTRADO`;
  - cada caso de uso de consulta rechaza un `Actor` sin rol permitido con `ROL_NO_AUTORIZADO`, sin pasar por la capa web.
- [ ] T072 [P] [US5] Pruebas de integración:
  - `T/pedidos/infrastructure/persistence/MisPedidosQueryIT.java`: orden por `fecha_registro` descendente, filtro por `estado`, lista vacía y paginación con "máximo 100";
  - `T/pedidos/infrastructure/persistence/HistorialQueryIT.java`: orden cronológico ascendente, con `cambio` antes y después en `MODIFICAR`, y paginación.
- [ ] T073 [P] [US5] Pruebas de aceptación API en `T/pedidos/api/MisPedidosApiIT.java`, validadas contra el contrato: US5-1…US5-5; `GET` del detalle devuelve `ETag`; 404 `PEDIDO_NO_ENCONTRADO`; 401 sin token en las tres consultas; "mis pedidos" con solo APROBADOR o AUDITOR → 403 `ROL_NO_AUTORIZADO`; un usuario con solo ADMINISTRADOR → 403 `ROL_NO_AUTORIZADO` en detalle e historial

### Implementation for User Story 5

- [ ] T074 [US5] Agregar `puedeConsultar(actor)` a `M/pedidos/domain/model/Pedido.java`, con el caso del creador
- [ ] T075 [US5] Crear puertos y casos de uso:
  - en `M/pedidos/application/port/in/`: `ConsultarMisPedidosUseCase`, `ConsultarDetallePedidoUseCase` y `ConsultarHistorialPedidoUseCase`;
  - en `ConsultaPedidosPort`: `misPedidos(UsuarioId, Optional<EstadoPedido>, page, size)`;
  - en `HistorialPedidoPort`: lectura paginada;
  - en `M/pedidos/application/usecase/`: `ConsultarMisPedidosService`, `ConsultarDetallePedidoService` y `ConsultarHistorialPedidoService`.
- [ ] T076 [US5] Agregar la consulta "mis pedidos" a `M/pedidos/infrastructure/adapter/out/persistence/ConsultaPedidosJpaAdapter.java` y la lectura paginada a `HistorialPersistenceAdapter.java`; cada `PedidoResumen` incluye `version`
- [ ] T077 [US5] Agregar `consultarMisPedidos`, `consultarDetallePedido` (con `ETag`) y `consultarHistorialPedido` a `M/pedidos/infrastructure/adapter/in/rest/PedidosController.java`
- [ ] T078 [US5] Refactor con las pruebas en verde

**Checkpoint**: las US1 a US5 funcionan.

---

## Phase 8: User Story 6 - Historial de auditoría (Priority: P6)

**Goal**: el Auditor consulta cualquier pedido y su historial completo sin poder actuar. Los
aprobadores ven el detalle y el historial de los pedidos que tienen pendientes o sobre los que ya
decidieron.

**Independent Test**: después de registro, envío, aprobación del Jefe y rechazo del Gerente,
`sofia` ve todos los eventos en orden cronológico con todos sus datos (US6-1…US6-5, SC-003,
SC-007).

### Contrato de la US6 (API First) ⚠️

- [ ] T079 [US6] Revisar en `api/openapi/pedidos-v1.yaml` que `consultarDetallePedido` y `consultarHistorialPedido` documentan el acceso del AUDITOR y de los aprobadores (FR-020, FR-021); Spectral en verde

### Tests de la US6 (escribir PRIMERO y verificar que FALLAN) ⚠️

- [ ] T080 [P] [US6] Pruebas unitarias en `T/pedidos/domain/model/PedidoVisibilidadTest.java` (R18). `puedeConsultar` es:
  - verdadero para el AUDITOR;
  - verdadero para el aprobador del nivel pendiente;
  - verdadero para un aprobador que ya decidió (el Jefe, tras pasar el pedido al Gerente);
  - falso para el Gerente asignado mientras el Jefe está pendiente;
  - falso para un usuario sin relación con el pedido.

  Además, en `T/pedidos/application/usecase/ConsultaPorRolServiceTest.java`: `ConsultarDetallePedidoService` y `ConsultarHistorialPedidoService` rechazan con `ROL_NO_AUTORIZADO` a un `Actor` con solo ADMINISTRADOR.
- [ ] T081 [P] [US6] Pruebas de aceptación API en `T/pedidos/api/AuditoriaApiIT.java`, validadas contra el contrato:
  - US6-1…US6-5;
  - el Auditor que registra, modifica, aprueba o anula → 403 `ROL_NO_AUTORIZADO`;
  - un usuario con solo ADMINISTRADOR → 403 `ROL_NO_AUTORIZADO` en todas las operaciones (el Administrador no tiene facultades en esta feature);
  - SC-003: cada acción (registrar, modificar, enviar, determinar ruta, aprobar, rechazar, anular) deja una entrada con actor, instante, estado origen y destino, y motivo o comentario.

### Implementation for User Story 6

- [ ] T082 [US6] Completar `puedeConsultar` en `M/pedidos/domain/model/Pedido.java` y `haDecidido(UsuarioId)` en `FlujoAprobacion.java` con los casos de T080
- [ ] T083 [US6] Hacer que `ConsultarDetallePedidoService` y `ConsultarHistorialPedidoService` en `M/pedidos/application/usecase/` admitan los roles AUDITOR y APROBADOR, y delegar la decisión en `puedeConsultar`
- [ ] T084 [US6] Refactor con las pruebas en verde

**Checkpoint**: las seis historias funcionan de forma independiente.

---

## Phase 9: Polish & Cross-Cutting Concerns

**Purpose**: rendimiento, documentación y verificación final (Definition of Done de la constitución).

- [ ] T085 [P] Prueba de rendimiento en `T/performance/RendimientoConsultasIT.java` (`@Tag("rendimiento")`, Testcontainers):
  - siembra 10 000 pedidos en todos los estados con `SiembraDatosSupport` (inserción por lotes);
  - 500 pendientes del aprobador que consulta;
  - 500 del Solicitante que consulta;
  - comprueba que el p95 es menor de 1 s en `consultarBandeja` y `consultarMisPedidos` (SC-008);
  - hace 20 llamadas de calentamiento y 200 mediciones por consulta, y calcula el p95 sobre esas mediciones;
  - el entorno de referencia es el runner `ubuntu-latest` del job `performanceTest`, que publica el resultado como artefacto del CI.
- [ ] T086 [P] Crear `docs/adr/0002-decisiones-plan-feature-001.md` con las decisiones de arquitectura del plan: organigrama como réplica de solo lectura (R3), `If-Match`/`ETag` (R8), idempotencia (R9) y precedencia de errores (R7)
- [ ] T087 [P] Actualizar `README.md`: requisitos, build, `docker compose up`, enlace a `quickstart.md` y al contrato
- [ ] T088 Verificar que `./gradlew build` está en verde: pruebas, JaCoCo ≥ 90 % en domain/application y ≥ 80 % global, ArchUnit, Spotless, Checkstyle y SpotBugs
- [ ] T089 Verificar que la imagen se construye, que `docker compose up` queda saludable (`/actuator/health/readiness` y `/actuator/health/liveness` responden `UP`) y que Trivy y gitleaks no tienen hallazgos bloqueantes
- [ ] T090 Ejecutar el recorrido y la tabla de comprobaciones de `specs/001-registro-aprobacion-pedidos/quickstart.md` y corregir las diferencias

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (fase 1)**: sin dependencias. T002–T005 tocan `build.gradle.kts`, así que van en secuencia después de T001.
- **Foundational (fase 2)**: depende de Setup y bloquea todas las historias.
- **US1 (fase 3)**: depende de Foundational. Es el MVP.
- **US2 (fase 4)**: depende de la US1, porque solo se aprueban pedidos enviados.
- **US3 (fase 5)**: depende de la US2 (amplía `aprobar` y `rechazar` al segundo nivel).
- **US4 (fase 6)**: depende de la US1. La prueba de concurrencia US2-7 (T064) depende además de la US2.
- **US5 (fase 7)**: depende de la US1.
- **US6 (fase 8)**: depende de la US5 (amplía detalle e historial). Su escenario completo necesita la US3.
- **Polish (fase 9)**: depende de todas las historias.

### User Story Dependencies

```text
Setup → Foundational → US1 ─┬─ US2 → US3
                            ├─ US4 (T064 necesita US2)
                            └─ US5 → US6 (escenario completo necesita US3)
```

Después de la US1, las ramas US2→US3, US4 y US5→US6 pueden avanzar en paralelo. Todas tocan
`Pedido.java` y `PedidosController.java`, así que conviene integrarlas en secuencia.

### Within Each User Story

- Revisión del contrato OpenAPI primero (Principio I).
- Pruebas escritas y FALLANDO antes de la implementación (Principio II).
- Dominio → aplicación → infraestructura (Principio III).
- Refactor solo con las pruebas en verde.

### Parallel Opportunities

- Setup: T006, T007 y T008.
- Foundational: pruebas T009–T013; implementación T014, T016, T017, T018 y T020.
- En cada historia, todas las tareas de prueba marcadas [P].
- US1: T031, T036 y T038 en paralelo (dominio, JPA y organigrama son archivos distintos).

---

## Parallel Example: User Story 1

```bash
# Después de T022 (contrato), lanzar juntas las pruebas de la US1:
Task: "T023 LineaPedidoValoresTest en T/pedidos/domain/model/"
Task: "T024 PedidoRegistroTest en T/pedidos/domain/model/"
Task: "T025 PoliticaAprobacionTest en T/pedidos/domain/model/"
Task: "T026 PedidoEnvioTest en T/pedidos/domain/model/"
Task: "T027 Fakes en memoria en T/pedidos/application/fakes/"
Task: "T029 Integración de adaptadores en T/pedidos/infrastructure/"
Task: "T030 RegistroEnvioApiIT en T/pedidos/api/"

# Después, en paralelo, la implementación en archivos independientes:
Task: "T031 Value objects en M/pedidos/domain/model/"
Task: "T036 Persistencia JPA en M/pedidos/infrastructure/adapter/out/persistence/"
Task: "T038 OrganigramaJdbcAdapter en M/pedidos/infrastructure/adapter/out/organigrama/"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Fase 1 (Setup), resolviendo primero los riesgos de T002 (openapi-generator con Spring Boot 4) y T003 (SpotBugs con Java 25).
2. Fase 2 (Foundational), incluido el riesgo de T013 (validador del contrato con OpenAPI 3.1).
3. Fase 3 (US1).
4. **STOP and VALIDATE**: registrar, modificar y enviar de punta a punta con el quickstart.

### Incremental Delivery

1. Setup + Foundational → base lista.
2. US1 → MVP: los pedidos se registran y quedan asignados.
3. US2 → flujo de un nivel (la mayoría de los pedidos).
4. US3 → flujo de dos niveles.
5. US4 → anulación.
6. US5 → consultas del Solicitante.
7. US6 → auditoría.
8. Polish → rendimiento, ADR, README y quickstart.

Cada historia se cierra con `./gradlew build` en verde y un PR pequeño (Principio VIII).

---

## Notes

- [P] = archivos distintos, sin dependencias pendientes.
- Verificar que cada prueba falla antes de implementar y dejar evidencia con commits `test:` previos a `feat:` (Principio II).
- Nunca editar el código generado desde OpenAPI. Si el contrato cambia, se cambia `api/openapi/pedidos-v1.yaml` y se regenera.
- Commits pequeños con Conventional Commits (`test:`, `feat:`, `refactor:`, `build:`, `docs:`).
- Las reglas de negocio solo viven en el dominio; los adaptadores no deciden reglas.
