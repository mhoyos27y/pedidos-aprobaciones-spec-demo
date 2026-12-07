/speckit.constitution

Crea la constitución del proyecto "Sistema de Pedidos y Aprobaciones". Debe ser la fuente de verdad no negociable que guíe /speckit.specify, /speckit.plan, /speckit.tasks y /speckit.implement. Redacta cada principio con lenguaje normativo (DEBE / NO DEBE / DEBERÍA), incluye una breve justificación por principio y criterios verificables de cumplimiento.

## Contexto del sistema

Plataforma para crear, enviar, revisar, aprobar, rechazar y cancelar pedidos, con flujos de aprobación configurables (uno o varios niveles, según monto, área o rol). Toda transición de estado debe quedar trazada y ser auditable.

## Principios fundamentales

### I. API First (no negociable)

- El contrato OpenAPI 3.1 DEBE escribirse, revisarse y versionarse ANTES de cualquier implementación. Ubicación: `api/openapi/*.yaml`.
- Los DTOs y las interfaces de los controladores DEBEN generarse desde el contrato con openapi-generator (plugin de Gradle). Está prohibido editar a mano el código generado.
- La API DEBE versionarse en la URL (`/api/v1/...`). Un cambio incompatible exige una nueva versión mayor.
- Los errores DEBEN seguir RFC 9457 (Problem Details), con códigos de error de negocio documentados.
- Paginación, filtrado, ordenamiento e idempotencia (header `Idempotency-Key` en los POST de creación) DEBEN definirse en el contrato.
- El pipeline DEBE validar el contrato (lint con Spectral) y detectar cambios incompatibles.

### II. Test First / TDD (no negociable)

- El ciclo Red → Green → Refactor es obligatorio: ninguna línea de código de producción sin una prueba que falle primero.
- En /speckit.tasks, las tareas de prueba DEBEN preceder a las de implementación.
- Pirámide de pruebas:
  - Unitarias del dominio (JUnit Jupiter + AssertJ), sin Spring y sin infraestructura.
  - Casos de uso con puertos simulados (Mockito) o fakes en memoria.
  - Integración de adaptadores con Testcontainers (PostgreSQL 16 real, nunca H2).
  - Pruebas de contrato que verifiquen que la API cumple el OpenAPI.
  - Pruebas de arquitectura con ArchUnit.
- Cobertura mínima (JaCoCo): dominio y aplicación ≥ 90 %, global ≥ 80 %. El build falla si no se alcanza.
- Las pruebas se nombran con el formato given_when_then o con un @DisplayName descriptivo en español.

### III. Arquitectura hexagonal (puertos y adaptadores)

- La dependencia va en una sola dirección: infrastructure → application → domain. El dominio NO DEBE depender de Spring, JPA, Jackson ni de ningún otro framework.
- domain: entidades, value objects, agregados (Pedido, FlujoAprobacion, Aprobacion), eventos de dominio, reglas e invariantes, y la máquina de estados del pedido.
- application: casos de uso (una clase por caso de uso), puertos de entrada (in) y de salida (out), y orquestación transaccional.
- infrastructure: adaptadores de entrada (REST generado desde OpenAPI) y de salida (persistencia JPA, mensajería, notificaciones). El mapeo entre entidades JPA y el modelo de dominio es explícito; las entidades JPA nunca salen del adaptador.
- Las reglas DEBEN verificarse automáticamente con ArchUnit en el build.
- El código se organiza por bounded context o módulo funcional (pedidos, aprobaciones, catálogo, usuarios) y, dentro de cada uno, por capa hexagonal. Se puede usar Spring Modulith para verificar los límites entre módulos.

### IV. Stack tecnológico obligatorio

- Java 25 (LTS): usar records, sealed interfaces para estados y resultados, pattern matching y virtual threads cuando aporten valor.
- Spring Boot 4.x (Spring Framework 7): Web MVC, Validation, Data JPA, Security, Actuator.
- PostgreSQL 16, con migraciones versionadas en Flyway. Prohibido usar `ddl-auto` con un valor distinto de `validate`.
- Gradle con Kotlin DSL, Gradle Wrapper obligatorio y Version Catalog (`gradle/libs.versions.toml`) como única fuente de versiones. Nada de versiones hardcodeadas en los build scripts.
- Docker: Dockerfile multi-stage con imagen base mínima, usuario no root y healthcheck, más docker-compose para el entorno local (app + PostgreSQL 16).
- Toda dependencia nueva requiere una justificación en plan.md.

### V. Integridad del dominio de aprobaciones

- El ciclo de vida del pedido DEBE modelarse como una máquina de estados explícita (BORRADOR → ENVIADO → EN_APROBACION → APROBADO | RECHAZADO | CANCELADO). El dominio rechaza las transiciones inválidas.
- Un usuario NO DEBE aprobar un pedido creado por él mismo (segregación de funciones).
- Toda transición registra quién, cuándo, desde qué estado, hacia qué estado y el motivo, en una auditoría inmutable.
- Se usa control de concurrencia optimista (versionado) para evitar aprobaciones dobles.
- Montos con BigDecimal y moneda explícita. Fechas en UTC con tipos java.time.

### VI. Seguridad

- Autenticación con OAuth2/OIDC (JWT, Resource Server) y autorización por roles (SOLICITANTE, APROBADOR, ADMINISTRADOR), aplicada también en los casos de uso.
- Validación de entrada en el borde (Bean Validation) y validación de invariantes en el dominio.
- Los secretos van solo en variables de entorno o en un gestor de secretos, nunca en el repositorio.
- Escaneo de dependencias y de la imagen Docker en el pipeline (OWASP Dependency-Check o Trivy).

### VII. Observabilidad y operación

- Logs estructurados en JSON con correlationId. Prohibido registrar datos sensibles.
- Actuator con health, readiness y liveness; métricas con Micrometer; trazas con OpenTelemetry.
- Configuración por perfiles (local, test, prod) siguiendo 12-Factor.

### VIII. Calidad y simplicidad

- YAGNI: no implementar nada que no esté en una especificación aprobada.
- Código limpio: métodos cortos y nombres tomados del lenguaje ubicuo del dominio (español para el dominio, inglés para lo técnico), aplicando el mismo criterio en todo el proyecto.
- Formato y análisis estático obligatorios: Spotless, Checkstyle o PMD, y SpotBugs o Error Prone.
- Pull requests pequeños, Conventional Commits y revisión obligatoria.

## Flujo de desarrollo (Definition of Done)

1. Especificación aprobada (/speckit.specify y /speckit.clarify).
2. Contrato OpenAPI actualizado y validado.
3. Plan técnico que pasa el "Constitution Check" (/speckit.plan).
4. Pruebas escritas y fallando, luego implementación hasta verde, y después refactor.
5. `./gradlew build` en verde: pruebas, cobertura, ArchUnit, lint y análisis estático.
6. La imagen Docker se construye y docker-compose levanta el sistema en estado saludable.
7. Documentación (README y ADRs en `docs/adr`) actualizada.

## Gobernanza

- Esta constitución prevalece sobre cualquier otra práctica o preferencia.
- Toda desviación DEBE documentarse en la sección "Complexity Tracking" del plan, con su justificación y la alternativa más simple que se descartó.
- Toda enmienda requiere un ADR, la aprobación del equipo y la actualización de la versión con SemVer (MAYOR: elimina o redefine principios; MENOR: agrega principios; PARCHE: aclaraciones).
- Incluir al final: Versión 1.0.0, fecha de ratificación y fecha de última enmienda.
- Al generar la constitución, propaga los cambios a las plantillas dependientes (plan-template.md, spec-template.md, tasks-template.md) y entrega el "Sync Impact Report".