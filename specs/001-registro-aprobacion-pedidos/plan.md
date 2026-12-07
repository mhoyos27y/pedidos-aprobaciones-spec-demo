# Implementation Plan: Registro y aprobación de pedidos

**Branch**: `001-plan-registro-aprobacion-pedidos` | **Date**: 2026-12-06 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/001-registro-aprobacion-pedidos/spec.md` (Approved)

Plan alineado con la Constitución v1.1.0 (`.specify/memory/constitution.md`).

## Summary

Servicio REST (`/api/v1`) donde:
- los Solicitantes registran pedidos en soles (1 a 50 líneas, hasta S/ 50 000.00), los modifican
  en borrador, los envían y los anulan;
- el primer Jefe de su línea jerárquica los aprueba o rechaza y, por encima de S/ 5 000.00,
  también el primer Gerente por encima de ese Jefe;
- cada acción queda en un historial inmutable que consultan el Solicitante, los aprobadores y el
  Auditor.

Enfoque técnico:
- Arquitectura hexagonal con un módulo `pedidos`. El agregado `Pedido` contiene el flujo de
  aprobación, de modo que todas las reglas y la máquina de estados quedan en el dominio.
- Contrato OpenAPI 3.1 primero, con interfaces generadas.
- PostgreSQL 16 con Flyway. La jerarquía se lee de una réplica de solo lectura del organigrama.
- JWT/OIDC para la identidad.
- Bloqueo optimista con `If-Match`/`ETag` e idempotencia por `Idempotency-Key`.

## Technical Context

**Language/Version**: Java 25 (LTS): records (value objects), sealed interfaces (errores de dominio), pattern matching, virtual threads

**Primary Dependencies**: Spring Boot 4.x (Spring Framework 7): Web MVC, Validation, Data JPA, Security (OAuth2 Resource Server), Actuator; Flyway; openapi-generator (plugin Gradle); Micrometer; Micrometer Tracing + OpenTelemetry (OTLP)

**Storage**: PostgreSQL 16, migraciones Flyway (`ddl-auto: validate`); esquemas `pedidos` y `organigrama` (réplica de solo lectura)

**Testing**: JUnit Jupiter + AssertJ, Mockito/fakes en memoria, Testcontainers (PostgreSQL 16), `spring-security-test`, `swagger-request-validator-mockmvc` (contrato), ArchUnit, JaCoCo (≥ 90 % domain/application, ≥ 80 % global)

**Build**: Gradle Kotlin DSL + Wrapper + Version Catalog (`gradle/libs.versions.toml`); Spotless, Checkstyle, SpotBugs

**Target Platform**: Contenedor Linux (Dockerfile multi-stage, usuario no root, HEALTHCHECK) + docker-compose local (app, PostgreSQL 16, Keycloak)

**Project Type**: web-service (REST API First, `/api/v1`)

**Módulos afectados**: `pedidos` (nuevo; incluye el flujo de aprobación) y paquete técnico `shared`. Paquete base `pe.pedidosaprobaciones` ([research R1](./research.md#r1-módulos-y-paquete-base)).

**Contrato OpenAPI**: `api/openapi/pedidos-v1.yaml`, nuevo, v1.0.0. Tiene 10 operaciones bajo `/api/v1/pedidos` y `/api/v1/bandeja` ([contracts/README.md](./contracts/README.md)). Es la primera versión, así que no hay cambios incompatibles.

**Performance Goals**: SC-008, el 95 % de las consultas de bandeja y de "mis pedidos" responde en menos de 1 s, con 10 000 pedidos en total y 500 por usuario ([R13](./research.md#r13-rendimiento-de-bandeja-y-mis-pedidos-sc-008)).

**Constraints**: historial inmutable y conservado indefinidamente (RN-14); una sola acción efectiva por pedido (RN-10); montos exactos sin redondeo (RN-12); la ruta y los aprobadores se fijan al enviar (RN-04); el organigrama es de solo lectura.

**Scale/Scope**: uso interno de una empresa; 10 operaciones; 6 historias de usuario; 21 FR; 14 RN.

**Nuevas dependencias**: ver la tabla "Dependencias nuevas".

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| # | Puerta | Principio | Pre-Fase 0 | Post-Fase 1 |
|---|--------|-----------|------------|-------------|
| G1 | Contrato OpenAPI 3.1 en `api/openapi/` definido antes de implementar; rutas `/api/v{N}`; errores RFC 9457 con códigos de negocio; paginación/filtrado/orden; `Idempotency-Key` en POST de creación; Spectral + detección de breaking changes | I | [x] | [x] |
| G2 | Tareas de prueba preceden a las de implementación y cubren dominio, casos de uso, integración (Testcontainers, sin H2), contrato y ArchUnit | II | [x] | [x] |
| G3 | Se mantienen umbrales JaCoCo (90 % domain/application, 80 % global) | II | [x] | [x] |
| G4 | Dependencias `infrastructure → application → domain`; dominio sin frameworks; una clase por caso de uso; entidades JPA no salen del adaptador; verificado con ArchUnit | III | [x] | [x] |
| G5 | Solo stack obligatorio; versiones solo en Version Catalog; dependencias nuevas justificadas | IV | [x] | [x] |
| G6 | Máquina de estados explícita; segregación de funciones (no autoaprobación); auditoría inmutable (quién, cuándo, origen, destino, motivo); bloqueo optimista; `BigDecimal` + moneda; UTC con `java.time` | V | [x] | [x] |
| G7 | JWT/OIDC; autorización por rol en borde y en caso de uso; Bean Validation en el borde; secretos fuera del repo; escaneo de dependencias/imagen | VI | [x] | [x] |
| G8 | Logs JSON con `correlationId` y sin datos sensibles; health/readiness/liveness; Micrometer; OpenTelemetry; perfiles local/test/prod | VII | [x] | [x] |
| G9 | Todo lo planificado proviene de la spec aprobada (YAGNI); lenguaje ubicuo (español dominio / inglés técnico); análisis estático en el build | VIII | [x] | [x] |

**Evidencia por puerta (post-diseño)**:

- **G1**:
  - Contrato `api/openapi/pedidos-v1.yaml` en OpenAPI 3.1, con todas las rutas bajo `/api/v1`.
  - Todas las respuestas 4xx usan `ProblemDetail` con `codigo` (enum `CodigoError`).
  - `page`/`size` en las colecciones; orden y filtros documentados (orden fijo según FR-014 y
    FR-015; filtro `estado` en "mis pedidos").
  - `Idempotency-Key` obligatoria en `POST /pedidos`, con la semántica documentada (R9).
  - Spectral y `oasdiff` en CI (R16).
  - `consultarBandeja` y `consultarHistorialPedido` tienen orden fijo y no tienen filtros porque
    así lo definen FR-015 y FR-017/US6. El contrato lo documenta en cada operación; añadir
    filtros sería YAGNI (Principio VIII).
- **G2**: la estrategia de pruebas está más abajo. `/speckit-tasks` debe poner las pruebas de cada
  historia antes de su implementación. Sin H2.
- **G3**: `jacocoTestCoverageVerification` enlazado a `check`; se excluye el código generado
  (R15).
- **G4**: las capas, los puertos y los adaptadores están en
  [data-model.md §3](./data-model.md#3-puertos). Hay 10 clases de caso de uso, una por puerto de
  entrada. Las reglas de ArchUnit están en R15.
- **G5**: solo se usa el stack obligatorio. Las dependencias que no fija la constitución están en
  la tabla de abajo; las versiones van solo en `libs.versions.toml`.
- **G6**:
  - `EstadoPedido` con transiciones explícitas y la precedencia de autorización (R7).
  - `registro_auditoria` de solo inserción, con `REVOKE` y un trigger (R12).
  - `@Version` con `If-Match` (R8).
  - `Dinero` con `BigDecimal` y `Moneda.PEN` (R11).
  - `Instant` en UTC.
- **G7**:
  - Resource Server con JWT.
  - Roles en la `SecurityFilterChain` y comprobados de nuevo en cada caso de uso (R4).
  - Bean Validation estructural en el borde e invariantes en el dominio (R6).
  - Secretos por variables de entorno.
  - Trivy y gitleaks en CI (R16).
- **G8**: logs estructurados nativos con un filtro de `correlationId`, probes de Actuator,
  Micrometer, OTLP y los tres perfiles (R17).
- **G9**:
  - Cada operación se traza a FR/RN (tabla de abajo).
  - Exclusiones YAGNI en R19 (umbrales no configurables, sin eventos, sin listado para el
    Auditor).
  - Nombres en español en el dominio e inglés en lo técnico ([data-model.md §1](./data-model.md#1-glosario-spec--código)).
  - Spotless, Checkstyle y SpotBugs en `check`.

Resultado: **todas las puertas pasan**; no hay violaciones que justificar.

## Trazabilidad: operación → requisitos

| Operación (`operationId`) | Caso de uso | Rol (borde) | FR | RN | Historias |
|---------------------------|-------------|-------------|----|----|-----------|
| `registrarPedido` | `RegistrarPedidoUseCase` | SOLICITANTE | FR-001, FR-002, FR-003, FR-005, FR-017 | RN-01, RN-03, RN-12, RN-13 | US1 |
| `modificarPedido` | `ModificarPedidoUseCase` | SOLICITANTE | FR-002, FR-004, FR-017 | RN-01, RN-02, RN-10, RN-12, RN-13 | US1 |
| `enviarPedido` | `EnviarPedidoUseCase` | SOLICITANTE | FR-006, FR-007, FR-017 | RN-04, RN-05, RN-07, RN-11 | US1 |
| `aprobarPedido` | `AprobarPedidoUseCase` | APROBADOR | FR-008, FR-009, FR-011, FR-012, FR-017, FR-019 | RN-05, RN-06, RN-07, RN-09, RN-10 | US2, US3 |
| `rechazarPedido` | `RechazarPedidoUseCase` | APROBADOR | FR-009, FR-010, FR-011, FR-012, FR-017, FR-019 | RN-06, RN-08, RN-09, RN-10 | US2, US3 |
| `anularPedido` | `AnularPedidoUseCase` | SOLICITANTE | FR-010, FR-013, FR-017 | RN-08, RN-09, RN-10 | US4 |
| `consultarMisPedidos` | `ConsultarMisPedidosUseCase` | SOLICITANTE | FR-014 | — | US5 |
| `consultarDetallePedido` | `ConsultarDetallePedidoUseCase` | SOLICITANTE, APROBADOR, AUDITOR | FR-016, FR-021 | — | US5, US6 |
| `consultarHistorialPedido` | `ConsultarHistorialPedidoUseCase` | SOLICITANTE, APROBADOR, AUDITOR | FR-016, FR-017, FR-018, FR-020 | RN-14 | US5, US6 |
| `consultarBandeja` | `ConsultarBandejaUseCase` | APROBADOR | FR-015 | RN-07 | US2, US3 |

Criterios de éxito:

| Criterio | Cómo se cumple |
|----------|----------------|
| SC-001 | 2 operaciones: `registrarPedido` + `enviarPedido` |
| SC-002 | 2 operaciones: `consultarBandeja` + `aprobarPedido`/`rechazarPedido` |
| SC-003 | Prueba de integración por acción que verifica la entrada del historial |
| SC-004 | R7 + pruebas de dominio y de integración |
| SC-005 | `PoliticaAprobacion` + pruebas de frontera |
| SC-006 | Una sola `@Version` por agregado; prueba de concurrencia |
| SC-007 | `consultarHistorialPedido` |
| SC-008 | R13 + `performanceTest` |
| SC-009 | Pruebas de frontera en el dominio y en la API |

## Estrategia de pruebas (Principio II)

Los nombres siguen `given_when_then`, con `@DisplayName` en español que cita la regla o el
escenario (p. ej. "RN-05: un total de 5 000.00 requiere solo Jefe").

1. **Dominio** (JUnit + AssertJ, sin Spring):
   - cada RN, incluidos los valores frontera de la spec (1/50 líneas; 1/9 999 de cantidad; 3/200
     caracteres de descripción; 10.500/10.555 de precio; S/ 5 000.00/5 000.01;
     S/ 50 000.00/50 000.01; motivos de 9/10/500/501 caracteres; solo espacios);
   - toda la máquina de estados, con una transición inválida por estado;
   - la precedencia de R7;
   - `PoliticaAprobacion.asignar` con organigramas de ejemplo: jefe directo sin rol Jefe; Gerente
     sin Jefe; Jefe creador; cima sin Gerente;
   - `puedeConsultar`.
2. **Casos de uso**: los 10 casos de uso con fakes en memoria (`InMemory…Adapter`) y `Clock` fijo.
   Comprueban la autorización por rol en el caso de uso, la idempotencia y que el historial se
   guarde con la acción.
3. **Integración de adaptadores** (Testcontainers con PostgreSQL 16):
   - persistencia y mapeo del agregado;
   - conflicto de `@Version` con dos aprobaciones concurrentes;
   - `UPDATE`/`DELETE` sobre `registro_auditoria` rechazados;
   - consulta recursiva del organigrama, incluido un ciclo en los datos;
   - secuencia del número de pedido;
   - restricción única de la idempotencia.
4. **API y contrato**:
   - `@SpringBootTest` + MockMvc + `jwt()` + Testcontainers, con un escenario de aceptación por
     prueba (US1-1…US6-5);
   - cada intercambio se valida contra el OpenAPI (R14);
   - 401 sin token y 403 por rol en cada endpoint.
5. **Arquitectura**: las reglas de ArchUnit de R15.
6. **Rendimiento** (`@Tag("rendimiento")`, tarea `performanceTest`): SC-008.

## Project Structure

### Documentation (this feature)

```text
specs/001-registro-aprobacion-pedidos/
├── spec.md
├── plan.md              # Este archivo
├── research.md          # Fase 0: decisiones R1–R19
├── data-model.md        # Fase 1: glosario, dominio, puertos, modelo relacional
├── quickstart.md        # Fase 1: validación de punta a punta
├── contracts/README.md  # Índice; la fuente de verdad es api/openapi/pedidos-v1.yaml
├── checklists/
└── tasks.md             # Fase 2 (/speckit-tasks)
```

### Source Code (repository root)

```text
api/openapi/
└── pedidos-v1.yaml                               # Contrato OpenAPI 3.1 (fuente de verdad)

gradle/libs.versions.toml                         # Única fuente de versiones
build.gradle.kts / settings.gradle.kts            # openApiGenerate, jacoco, spotless, checkstyle, spotbugs, performanceTest
config/checkstyle/checkstyle.xml
.spectral.yaml
.github/workflows/ci.yml                          # build, spectral, oasdiff, trivy, gitleaks, performanceTest

src/main/java/pe/pedidosaprobaciones/
├── PedidosAprobacionesApplication.java
├── pedidos/
│   ├── domain/
│   │   ├── model/          # Pedido, LineaPedido, FlujoAprobacion, Aprobacion, RegistroAuditoria,
│   │   │                   # value objects (Dinero, PrecioUnitario, Motivo…), enums, PoliticaAprobacion,
│   │   │                   # LineaJerarquica, Actor
│   │   └── exception/      # ReglaNegocioException (sealed) + CodigoError
│   ├── application/
│   │   ├── port/in/        # 10 *UseCase + comandos/consultas (records)
│   │   ├── port/out/       # PedidoRepositoryPort, HistorialPedidoPort, ConsultaPedidosPort,
│   │   │                   # NumeroPedidoPort, SolicitudRegistroPort, OrganigramaPort
│   │   └── usecase/        # 10 *Service (una clase por caso de uso, @Transactional)
│   └── infrastructure/
│       ├── adapter/in/rest/            # PedidosController, BandejaController (implementan las interfaces generadas) + mappers
│       └── adapter/out/
│           ├── persistence/            # *JpaEntity, *JpaRepository, *PersistenceAdapter, mappers
│           └── organigrama/            # OrganigramaJdbcAdapter (WITH RECURSIVE)
└── shared/
    └── infrastructure/
        ├── security/       # SecurityFilterChain, conversor de roles JWT, AccessDenied/EntryPoint → ProblemDetail
        ├── web/            # ProblemDetailExceptionHandler, CorrelationIdFilter
        └── config/         # Clock, virtual threads, observabilidad

src/main/resources/
├── application.yml, application-{local,test,prod}.yml
└── db/
    ├── migration/
    │   ├── V1__esquema_pedidos.sql
    │   ├── V2__esquema_organigrama.sql
    │   └── V3__auditoria_inmutable.sql
    └── seed/local/R__organigrama_local.sql   # solo perfil local

src/test/java/pe/pedidosaprobaciones/
├── pedidos/domain/                 # Unitarias
├── pedidos/application/            # Casos de uso con fakes
├── pedidos/infrastructure/         # Integración de adaptadores (Testcontainers)
├── pedidos/api/                    # Aceptación por escenario (MockMvc + jwt + contrato)
├── contract/                       # Configuración del validador OpenAPI
├── architecture/                   # ArchUnit
└── performance/                    # SC-008 (@Tag("rendimiento"))

build/generated/openapi/            # Código generado: NO editar ni versionar
Dockerfile
docker-compose.yml                  # app + postgres:16 + keycloak (realm de desarrollo)
docker/keycloak/realm-pedidos.json  # solo local
docs/adr/
```

**Structure Decision**: un módulo funcional `pedidos` organizado por capa hexagonal y un paquete
técnico `shared`. Los módulos `aprobaciones`, `catalogo` y `usuarios` no se crean (R1).

## Dependencias nuevas

> Las que fija la constitución (Spring Boot, Flyway, openapi-generator, Testcontainers, ArchUnit,
> JaCoCo, Micrometer, OpenTelemetry) no se repiten aquí.

| Dependencia (alias en libs.versions.toml) | Propósito | Alternativa descartada y por qué |
|-------------------------------------------|-----------|----------------------------------|
| `swagger-request-validator-mockmvc` | Pruebas de contrato (Principio II, capa 4) | Spring Cloud Contract: es consumer-driven y duplica el contrato (R14) |
| `spring-security-test` | `jwt()` en las pruebas de MockMvc | IdP real en las pruebas: lento y frágil |
| `spotless` (google-java-format), `checkstyle`, `spotbugs` (plugins) | Variantes elegidas para el análisis estático obligatorio (VIII) | PMD y Error Prone: equivalentes; Error Prone queda de reserva si SpotBugs no soporta Java 25 (R15) |
| `foojay-resolver` (plugin de settings `org.gradle.toolchains.foojay-resolver-convention`) | Descarga automática del JDK 25 que fija el toolchain, para builds reproducibles en local y en CI (IV) | Exigir un JDK 25 instalado a mano: el build falla en máquinas sin él y la versión depende de cada entorno |
| Imagen `keycloak` (solo docker-compose local) | Emisor OIDC local para obtener JWT reales en el quickstart | Emisor JWT simulado: no reproduce el flujo OIDC (R4) |
| Imágenes de CI: `stoplight/spectral`, `tufin/oasdiff`, `aquasec/trivy`, `zricethezav/gitleaks` | Puertas del pipeline (I, VI) | OWASP Dependency-Check: lento y requiere una clave de NVD (R16) |

## Riesgos y verificaciones tempranas

| Riesgo | Verificación | Plan B |
|--------|--------------|--------|
| `openapi-generator` aún sin soporte completo para Spring Boot 4 / Jakarta EE 11 | Primera tarea de build: generar y compilar | Ajustar opciones o plantillas (sin editar el código generado) |
| Soporte parcial de OpenAPI 3.1 en `swagger-request-validator` | Primera prueba de contrato | Simplificar las construcciones 3.1 del contrato (p. ej. `type: [x, 'null']`) |
| SpotBugs con bytecode de Java 25 | Primera tarea de análisis estático | Error Prone |
| Spectral no se pudo ejecutar en local durante el plan (Node antiguo) | Job de CI | — |
| Un solo usuario de BD anula el `REVOKE` del historial y el `GRANT SELECT` del organigrama | T029 con dos usuarios: `DB_MIGRATION_USER` (Flyway) y `DB_APP_USER` (aplicación) | — (obligatorio) |

## Observaciones para el negocio (no decididas en el plan)

- **Búsqueda para el Auditor**: US6 y FR-016 permiten consultar "cualquier pedido", pero solo por
  número. No hay listado ni búsqueda (R19). Si el Auditor necesita buscar por fecha, estado o
  solicitante, hay que ampliar la spec.
- **Códigos técnicos nuevos**: `SOLICITUD_INVALIDA`, `PEDIDO_NO_ENCONTRADO`,
  `IDEMPOTENCIA_CONFLICTO`, `PRECONDICION_REQUERIDA`, `NO_AUTENTICADO` y `ERROR_INTERNO` no están
  en la spec. Son técnicos y no
  cambian reglas de negocio.

## Complexity Tracking

No aplica: el Constitution Check no tiene violaciones.
