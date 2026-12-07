# Research: Registro y aprobación de pedidos

**Feature**: `001-registro-aprobacion-pedidos` · **Fecha**: 2026-12-06 · **Plan**: [plan.md](./plan.md)

Fuentes de verdad: [spec.md](./spec.md) (aprobada) y la constitución v1.1.0
(`.specify/memory/constitution.md`). El stack (Java 25, Spring Boot 4.x, PostgreSQL 16, Gradle
Kotlin DSL, Docker) lo fija el Principio IV y no se discute aquí; este documento resuelve las
decisiones que la constitución deja abiertas.

Cada decisión sigue el formato **Decisión / Razón / Alternativas consideradas**.

---

## R1. Módulos y paquete base

- **Decisión**: paquete base `pe.pedidosaprobaciones`. Un único módulo funcional, `pedidos`, que
  contiene el registro, el flujo de aprobación y el historial; más un paquete técnico `shared`
  (seguridad, manejo de errores RFC 9457, `correlationId`, configuración). No se crean los
  módulos `aprobaciones`, `catalogo` ni `usuarios` en esta feature.
- **Razón**: el flujo de aprobación forma parte del agregado `Pedido` (ver R2); separarlo en otro
  módulo partiría un mismo agregado entre módulos. El organigrama solo se lee (ver R3) y cabe
  como adaptador de salida de `pedidos`. Catálogo y gestión de usuarios están fuera de alcance
  (YAGNI, Principio VIII).
- **Alternativas consideradas**: módulos `pedidos` + `aprobaciones` + `usuarios` (descartada:
  dependencias cruzadas sobre el mismo agregado y un módulo `usuarios` sin casos de uso propios);
  Spring Modulith (descartada por ahora: con un módulo, ArchUnit basta; se puede añadir cuando
  existan varios).

## R2. Modelo de agregado

- **Decisión**: `Pedido` es la raíz del agregado y contiene sus `LineaPedido`, su
  `FlujoAprobacion` (niveles requeridos y aprobadores asignados) y sus `Aprobacion` (decisión por
  nivel). La máquina de estados (`EstadoPedido`) y todas las reglas RN-01…RN-14 viven en el
  dominio. Cada operación devuelve las entradas de `RegistroAuditoria` que produjo, y se
  persisten en la misma transacción.
- **Razón**: RN-10 y SC-006 exigen que solo prospere una acción por pedido; un único agregado con
  una única versión optimista lo garantiza sin coordinación entre agregados. Constitución V
  (máquina de estados explícita, segregación de funciones, auditoría) y III (reglas solo en
  dominio).
- **Alternativas consideradas**: `Aprobacion` como agregado propio (descartada: necesitaría
  consistencia eventual o bloqueo entre dos agregados para RN-08/RN-10); eventos de dominio para
  generar el historial (descartada por YAGNI: no hay consumidores; notificaciones fuera de
  alcance).

## R3. Fuente del organigrama (decisión del usuario, 2026-12-06)

- **Decisión**: puerto de salida `OrganigramaPort` con un adaptador JDBC que lee una **tabla
  réplica de solo lectura** en el esquema `organigrama` (`usuario` con `superior_id` y nombre;
  `usuario_rol_aprobacion` con `JEFE`/`GERENTE`). Un proceso externo, fuera de alcance, la
  mantiene sincronizada con el mecanismo de identidad corporativo. Flyway crea la estructura (el
  contrato de la réplica); el usuario de base de datos de la aplicación solo tiene `SELECT` sobre
  ese esquema. El adaptador obtiene la línea jerárquica ascendente con una consulta recursiva
  (`WITH RECURSIVE … CYCLE`) y se la entrega al dominio, que aplica RN-07 y RN-11.
- **Razón**: el JWT solo trae los roles de quien actúa, no la jerarquía ni los roles de los
  superiores. Una tabla local hace la asignación rápida y determinista, y se prueba con
  Testcontainers. El algoritmo (primer Jefe; primer Gerente por encima de ese Jefe) queda en el
  dominio, no en SQL.
- **Alternativas consideradas**: API HTTP del directorio corporativo (descartada: el contrato no
  existe y acopla al proveedor); atributos del usuario en el IdP (descartada: acopla la regla de
  negocio a un proveedor de identidad concreto y complica las pruebas).
- **Datos locales y de prueba**: una ubicación Flyway adicional (`db/seed/local`), activa solo en
  el perfil `local`, siembra un organigrama de ejemplo; las pruebas siembran sus propios datos.

## R4. Identidad y autorización

- **Decisión**: Spring Security OAuth2 Resource Server con JWT (Principio VI). El `sub` del token
  es el `UsuarioId` y coincide con `organigrama.usuario.id`. Los roles de la constitución
  (`SOLICITANTE`, `APROBADOR`, `AUDITOR`, `ADMINISTRADOR`) llegan en un claim configurable
  (`app.security.roles-claim`; en Keycloak, `realm_access.roles`). Que un aprobador actúe como
  Jefe o como Gerente **no** depende del token: depende de que esté asignado al nivel pendiente
  (RN-07), según la réplica del organigrama.
  - **Borde**: reglas por ruta y método en la `SecurityFilterChain`. Por ejemplo, `POST /pedidos`
    exige `SOLICITANTE`, `/bandeja` exige `APROBADOR` y las consultas de detalle e historial
    admiten `SOLICITANTE`, `APROBADOR` o `AUDITOR`. Los rechazos devuelven Problem Details con el
    código `ROL_NO_AUTORIZADO`.
  - **Caso de uso**: cada caso de uso recibe un `Actor` (id + roles) y vuelve a comprobar el rol;
    el dominio comprueba la propiedad del pedido, la asignación y la segregación de funciones.
  - **Entorno local**: Keycloak en `docker-compose`, con un realm importado (usuarios de ejemplo
    con `id` fijo, iguales a los de la siembra del organigrama).
  - **Pruebas**: `spring-security-test` (`jwt()`) en MockMvc, sin IdP real.
- **Razón**: defensa en profundidad exigida por la constitución VI. Separar el rol de la
  constitución (`APROBADOR`) de la asignación concreta (Jefe/Gerente) evita depender de claims
  propios del IdP para RN-07.
- **Alternativas consideradas**: roles `JEFE`/`GERENTE` en el token (descartada: la constitución
  define `APROBADOR` y la asignación ya la determina el organigrama); emisor JWT simulado en local
  (descartada: Keycloak reproduce mejor el flujo real y no afecta producción).

## R5. Contrato OpenAPI y generación de código

- **Decisión**: el contrato vive en `api/openapi/pedidos-v1.yaml` (OpenAPI 3.1, base
  `/api/v1`). `openapi-generator` (plugin Gradle, generador `spring`) genera las interfaces y los
  DTOs en `build/generated/openapi` en cada build, con `interfaceOnly=true`, `useBeanValidation=true`,
  `useSpringBoot3`/opción equivalente para Spring Boot 4 y `openApiNullable=false`. El
  controlador implementa la interfaz generada y mapea DTO ↔ comando de forma explícita.
- **Razón**: Principio I (API First, ubicación única, código generado no versionado). Se desactiva
  `openApiNullable` porque su módulo de Jackson es una dependencia adicional y Spring Boot 4 usa
  Jackson 3. Las anotaciones `com.fasterxml.jackson.annotation` siguen siendo compatibles con
  Jackson 3.
- **Riesgo a verificar en la primera tarea de build**: que la versión de `openapi-generator`
  elegida soporte Spring Boot 4 / Jakarta EE 11. Si genera imports de Spring Boot 3, se ajustan
  las opciones o la plantilla; no se edita el código generado.
- **Alternativas consideradas**: code-first con springdoc (descartada: viola el Principio I);
  copia del contrato en `specs/.../contracts/` (descartada: la constitución exige una ubicación
  única; `contracts/README.md` solo la referencia).

## R6. Validación: borde frente a dominio, y estados HTTP

- **Decisión**: el contrato y Bean Validation en el borde validan solo **estructura**: tipos,
  formato y límites amplios contra abuso (p. ej. `maxLength: 2000`, `maxItems: 200`). Las reglas
  de negocio (RN-01, RN-09, RN-12, RN-13) se documentan en el contrato con su ID de regla, pero
  las aplica el dominio, que devuelve el código de error de la spec.
  - **400**: datos de la solicitud inválidos. Se usa el código de negocio que corresponda
    (`LINEA_DATOS_INVALIDOS`, `PRECIO_DECIMALES_EXCEDIDOS`, `PEDIDO_CANTIDAD_LINEAS_INVALIDA`,
    `PEDIDO_MONTO_MAXIMO_EXCEDIDO`, `MOTIVO_REQUERIDO`, `TEXTO_LONGITUD_INVALIDA`), o
    `SOLICITUD_INVALIDA` si el JSON está mal formado. Una cantidad no entera en una línea se
    traduce a `LINEA_DATOS_INVALIDOS`.
  - **401**: `NO_AUTENTICADO` (código técnico nuevo), sin token o token inválido.
  - **403**: `ROL_NO_AUTORIZADO`, `PEDIDO_NO_PERTENECE_AL_USUARIO`,
    `APROBACION_AUTOAPROBACION_PROHIBIDA`, `APROBADOR_NO_ASIGNADO`.
  - **404**: `PEDIDO_NO_ENCONTRADO` (código técnico nuevo).
  - **409**: `PEDIDO_NO_EDITABLE`, `PEDIDO_TRANSICION_INVALIDA`,
    `APROBACION_NIVEL_NO_HABILITADO`, `PEDIDO_MODIFICADO_CONCURRENTEMENTE`,
    `IDEMPOTENCIA_CONFLICTO` (código técnico nuevo; ver R9).
  - **422**: `RUTA_APROBACION_INCOMPLETA`. La solicitud es válida, pero el organigrama no permite
    enviarla.
  - **428**: `PRECONDICION_REQUERIDA` (código técnico nuevo), cuando falta `If-Match` (ver R8).
  - **500**: `ERROR_INTERNO` (código técnico nuevo), ante un error inesperado; no expone detalles
    internos.
- **Razón**: si el borde aplicara las reglas de negocio, se perderían los códigos de la spec
  (p. ej. un `@Size(max=50)` generado devolvería un error genérico) y las reglas quedarían
  duplicadas. La regla de "medir sin espacios" (RN-09, RN-12) no se puede expresar en JSON
  Schema. Así se cumple el Principio VI (entrada validada en el borde) y el V (invariantes en el
  dominio).
- **Alternativas consideradas**: codificar las reglas en JSON Schema y traducir cada violación de
  Bean Validation a un código (descartada: frágil y duplicada); usar 422 para todas las reglas de
  datos (descartada: 400 para datos inválidos es más predecible para los clientes).

## R7. Precedencia de errores en decisiones (pendiente de la checklist, US3-4)

- **Decisión**: al aprobar o rechazar, el dominio evalúa en este orden y devuelve el primer error:
  1. Estado distinto de `EN_APROBACION` → `PEDIDO_TRANSICION_INVALIDA`.
  2. El actor es el creador → `APROBACION_AUTOAPROBACION_PROHIBIDA`.
  3. El actor está asignado a un nivel posterior al pendiente → `APROBACION_NIVEL_NO_HABILITADO`.
  4. El actor no es el aprobador asignado al nivel pendiente → `APROBADOR_NO_ASIGNADO`.
- **Razón**: la segregación de funciones (SC-004) es la regla más importante y su código debe ser
  explícito. Por RN-07, el creador nunca queda asignado, así que sin esta precedencia US3-4
  devolvería `APROBADOR_NO_ASIGNADO` y ocultaría la causa.
- **Alternativas consideradas**: comprobar primero la asignación (descartada por el motivo
  anterior).

## R8. Concurrencia

- **Decisión**: bloqueo optimista con `@Version` en la entidad JPA del pedido (Principio V). Las
  respuestas de un pedido incluyen `ETag` con su versión. Las operaciones que cambian un pedido
  existente (modificar, enviar, aprobar, rechazar, anular) exigen `If-Match`: si no viene,
  devuelven 428; si no coincide con la versión actual o hay conflicto al guardar, devuelven 409
  `PEDIDO_MODIFICADO_CONCURRENTEMENTE`.
  Las respuestas de colección (`ItemBandeja`, `PedidoResumen`) y de detalle (`Pedido`) incluyen
  el campo `version`, que es el valor que se envía en `If-Match`. Así el aprobador decide en 2
  operaciones (SC-002) y el Solicitante registra y envía en 2 (SC-001), sin un GET intermedio.
- **Razón**: RN-10 dice que una acción basada en un estado que ya cambió se rechaza. `@Version`
  cubre las acciones simultáneas; `If-Match` cubre las secuenciales (por ejemplo, dos
  modificaciones seguidas, donde la segunda se haría sobre datos viejos).
- **Alternativas consideradas**: solo `@Version` (descartada: no detecta la actualización
  perdida en acciones secuenciales); bloqueo pesimista (descartada: retiene conexiones y la
  constitución pide bloqueo optimista).

## R9. Idempotencia del registro (FR-005)

- **Decisión**: `POST /pedidos` exige la cabecera `Idempotency-Key` (identificador de solicitud
  de FR-005). La tabla `pedidos.solicitud_registro` guarda clave, usuario, hash del contenido,
  pedido creado y respuesta, con clave única `(usuario_id, clave)`, en la misma transacción que
  el pedido.
  - Misma clave con el mismo contenido: se devuelve la respuesta original (201).
  - Misma clave con contenido distinto: 409 `IDEMPOTENCIA_CONFLICTO`.
  - Dos peticiones simultáneas: la restricción única resuelve la carrera; la perdedora relee y
    devuelve la respuesta guardada.
  - Las claves se conservan sin depuración en esta versión.
- **Razón**: lo exigen el Principio I y FR-005. Que la clave sea por usuario evita colisiones
  entre clientes.
- **Alternativas consideradas**: caché en memoria o Redis (descartada: no es transaccional con el
  pedido y añade infraestructura); deduplicar por contenido (descartada: FR-005 dice que dos
  registros iguales con distinto identificador son dos pedidos).

## R10. Número de pedido

- **Decisión**: secuencia PostgreSQL `pedidos.numero_pedido_seq`, con formato
  `PED-{año UTC de registro}-{secuencia de 6 dígitos con ceros}` (p. ej. `PED-2026-000123`). La
  secuencia es global y no se reinicia cada año. El número es el identificador público en la API;
  internamente el pedido tiene además un id UUID.
- **Razón**: único (FR-003), legible para personas y para el Auditor, sin coordinación entre
  procesos.
- **Alternativas consideradas**: UUID en la API (descartada: poco legible para el Auditor);
  contador por año en una tabla (descartada: complejidad sin requisito).

## R11. Dinero y precisión

- **Decisión**: el value object `Dinero` usa `BigDecimal` con escala 2 y `Moneda.PEN` (Principio
  V: moneda explícita en el modelo, aunque la API no la recibe, RN-03). `PrecioUnitario` acepta un
  valor si, después de `stripTrailingZeros()`, su escala es ≤ 2. Si no, devuelve
  `PRECIO_DECIMALES_EXCEDIDOS`. Nunca redondea. En base de datos se usa `numeric(9,2)`, porque el
  máximo es S/ 50 000.00 (RN-13). En la API, los montos son `number`, deserializados como
  `BigDecimal`.
- **Razón**: RN-12 y RN-13; la constitución prohíbe `double`/`float`.
- **Alternativas consideradas**: montos como `string` en JSON (descartada: menos natural para los
  clientes, y `BigDecimal` en el servidor ya evita la pérdida de precisión).

## R12. Historial inmutable

- **Decisión**: tabla `pedidos.registro_auditoria` de solo inserción, con estas columnas: acción,
  actor (o `SISTEMA` para el paso automático ENVIADO → EN_APROBACION), `instante timestamptz`
  UTC, estado origen y destino, texto (motivo o comentario) y `detalle jsonb` (líneas y total
  antes y después en las modificaciones, FR-017). Se impide alterarla de dos formas: `REVOKE
  UPDATE, DELETE` para el usuario de la aplicación y un trigger que lanza una excepción ante
  `UPDATE`/`DELETE`. Una prueba de integración lo verifica.
- **Razón**: Principio V, FR-017, FR-018 y RN-14.
- **Alternativas consideradas**: event sourcing (descartada: complejidad sin requisito); historial
  en la misma tabla del pedido (descartada: no se puede hacer inmutable).

## R13. Rendimiento de bandeja y "mis pedidos" (SC-008)

- **Decisión**: columna desnormalizada `aprobador_pendiente_id` en `pedido`, que se actualiza en
  cada transición, más dos índices:
  - Bandeja: índice parcial `(aprobador_pendiente_id, fecha_envio) WHERE estado = 'EN_APROBACION'`.
  - "Mis pedidos": índice `(creador_id, fecha_registro DESC)` y `(creador_id, estado, fecha_registro DESC)`.
  - Paginación por página y tamaño (por defecto 20, máximo 100).
  - Una prueba de rendimiento etiquetada (`@Tag("rendimiento")`, tarea Gradle propia y job de CI
    aparte) siembra 10 000 pedidos y comprueba que el p95 es menor de 1 s para ambas consultas.
- **Razón**: el volumen de SC-008 es pequeño; con índices adecuados sobra margen. Que la prueba
  vaya aparte evita resultados intermitentes en `check`.
- **Alternativas consideradas**: consultar la bandeja uniendo con `aprobacion` (descartada: más
  costosa y más difícil de indexar); paginación por cursor (descartada: innecesaria con este
  volumen).

## R14. Pruebas de contrato

- **Decisión**: `swagger-request-validator-mockmvc` (Atlassian) valida, en las pruebas de
  integración con MockMvc, que cada petición y respuesta cumple `api/openapi/pedidos-v1.yaml`.
- **Riesgo a verificar**: el soporte de OpenAPI 3.1 de la librería es parcial. Si alguna
  construcción del contrato no se soporta, se simplifica el contrato (sin perder el significado)
  o se registra la alternativa en `plan.md`. Se verifica en la primera tarea de pruebas de
  contrato.
- **Alternativas consideradas**: Spring Cloud Contract (descartada: es consumer-driven y duplica
  el contrato); Schemathesis en CI (útil como complemento futuro, pero no como prueba del build).

## R15. Calidad y análisis estático

- **Decisión**: Spotless (formato google-java-format), Checkstyle y SpotBugs enlazados a `check`.
  JaCoCo con `jacocoTestCoverageVerification`: ≥ 90 % en `..domain..` y `..application..`, ≥ 80 %
  global. Se excluye el código generado. ArchUnit (R1, Principio III) incluye estas reglas:
  - El dominio no usa frameworks.
  - `application` no depende de `infrastructure`.
  - Las clases `@Entity` no salen de `..infrastructure..persistence..`.
  - Cada caso de uso implementa un puerto de entrada.
  - No se usan `double`/`float` para montos ni `LocalDateTime`/`Date`.
- **Riesgo a verificar**: compatibilidad de SpotBugs con el bytecode de Java 25. Si no la hay, se
  usa Error Prone (la constitución admite cualquiera de los dos).
- **Alternativas consideradas**: PMD en lugar de Checkstyle (equivalente; se elige Checkstyle por
  su configuración de estilo más directa).

## R16. Seguridad en el pipeline

- **Decisión**: Trivy escanea las dependencias (`trivy fs`) y la imagen (`trivy image`) y falla
  con severidad alta o crítica. Gitleaks escanea secretos. Spectral hace lint del contrato y
  `oasdiff breaking` compara el contrato con el de `main`. Un job valida que los mensajes de
  commit cumplen Conventional Commits (expresión regular en shell, sin dependencias nuevas). Todo
  corre en GitHub Actions y bloquea el merge.
- **Razón**: Principios I, VI y VIII. Trivy cubre dependencias e imagen con una sola herramienta.
- **Alternativas consideradas**: OWASP Dependency-Check (descartada: lenta y requiere una clave
  de la API de NVD; Trivy cumple el mismo criterio).
- **Nota**: en la primera versión no hay contrato publicado previo; la comprobación de cambios
  incompatibles se activa desde el primer merge a `main`.

## R17. Observabilidad

- **Decisión**:
  - Logs estructurados nativos de Spring Boot (`logging.structured.format.console`, formato
    Logstash JSON).
  - Un filtro de `correlationId` lee `X-Correlation-Id` o genera un UUID, lo pone en el MDC, lo
    devuelve en la respuesta y lo incluye en los Problem Details.
  - Actuator: `health`, `readiness` y `liveness`.
  - Micrometer para métricas y Micrometer Tracing con bridge OpenTelemetry y exportador OTLP para
    trazas.
  - Perfiles `local`, `test` y `prod`.
  - Virtual threads activados (`spring.threads.virtual.enabled`).
  - No se registran tokens, motivos ni comentarios en los logs.
- **Razón**: Principio VII sin dependencias extra de logging.
- **Alternativas consideradas**: logstash-logback-encoder (descartada: Spring Boot ya incluye el
  formato estructurado).

## R18. Visibilidad de detalle e historial (FR-020, FR-021)

- **Decisión**: el dominio expone `Pedido.puedeConsultar(actor)`, que es verdadero en estos casos:
  - El actor es el creador.
  - El actor tiene rol `AUDITOR`.
  - El actor es el aprobador del nivel pendiente.
  - El actor ya decidió sobre algún nivel del pedido.

  Un Gerente asignado no ve el pedido mientras el nivel Jefe siga pendiente.
- **Razón**: aplica exactamente FR-020, FR-021 y la decisión de la checklist (CHK008).

## R19. Exclusiones explícitas (YAGNI)

- Umbral de Gerente (S/ 5 000.00) y monto máximo (S/ 50 000.00) como constantes del dominio, no
  configurables (RN-05: "solo cambia con una nueva versión de esta especificación").
- Sin eventos de dominio, mensajería ni notificaciones.
- Sin listado ni búsqueda de pedidos para el Auditor: consulta por número (US6 no pide listado).
- Sin depuración de claves de idempotencia ni del historial (RN-14).
- Sin reasignación de aprobadores (limitación conocida de la spec).
