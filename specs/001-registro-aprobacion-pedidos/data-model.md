# Data Model: Registro y aprobación de pedidos

**Feature**: `001-registro-aprobacion-pedidos` · **Fecha**: 2026-12-06 · **Plan**: [plan.md](./plan.md)

Lenguaje ubicuo (Principio VIII): el dominio usa español (`Pedido`, `aprobar`); lo técnico, inglés
(`Repository`, `Adapter`, `JpaEntity`). Paquete del dominio:
`pe.pedidosaprobaciones.pedidos.domain.model`.

## 1. Glosario spec → código

| Spec | Dominio (Java) | API (JSON) | Base de datos |
|------|----------------|------------|---------------|
| Pedido | `Pedido` | `Pedido`, `PedidoResumen` | `pedidos.pedido` |
| Número de pedido | `NumeroPedido` | `numero` | `pedido.numero` |
| Línea de pedido | `LineaPedido` | `LineaPedido` | `pedidos.linea_pedido` |
| Flujo de aprobación | `FlujoAprobacion` | `nivelesRequeridos` | `pedidos.aprobacion` (una fila por nivel) |
| Aprobación (decisión de un nivel) | `Aprobacion` | dentro de `Pedido.aprobaciones` | `pedidos.aprobacion` |
| Registro de auditoría / historial | `RegistroAuditoria` | `EntradaHistorial` | `pedidos.registro_auditoria` |
| Solicitante / Jefe / Gerente / Auditor | `Rol.SOLICITANTE` / `NivelAprobacion.JEFE` / `NivelAprobacion.GERENTE` / `Rol.AUDITOR` | `SOLICITANTE`, `JEFE`, `GERENTE`, `AUDITOR` | `organigrama.usuario_rol_aprobacion.rol` (JEFE/GERENTE) |
| Aprobador (rol de la constitución) | `Rol.APROBADOR` | — (claim del token) | — |
| Estados | `EstadoPedido`: `BORRADOR`, `ENVIADO`, `EN_APROBACION`, `APROBADO`, `RECHAZADO`, `CANCELADO` | igual | `pedido.estado` |
| Anular | `Pedido.anular(...)` | `POST …/anulacion` | acción `ANULAR` |
| Bandeja | `ConsultarBandejaUseCase` | `GET /bandeja` | índice parcial (R13) |
| Mis pedidos | `ConsultarMisPedidosUseCase` | `GET /pedidos` | índices de creador |
| Identificador de solicitud (FR-005) | `ClaveIdempotencia` | cabecera `Idempotency-Key` | `pedidos.solicitud_registro` |
| Organigrama / línea jerárquica | `LineaJerarquica`, `MiembroOrganigrama` | — | `organigrama.usuario` |

## 2. Modelo de dominio

### Value objects (records inmutables)

| Value object | Contenido | Invariantes (regla) |
|--------------|-----------|---------------------|
| `UsuarioId` | `String valor` (= `sub` del JWT) | No vacío |
| `Actor` | `UsuarioId id`, `Set<Rol> roles` | — |
| `NumeroPedido` | `String valor` | Formato `PED-\d{4}-\d{6,}` (R10) |
| `Dinero` | `BigDecimal monto`, `Moneda moneda` | Escala 2; `Moneda.PEN` (RN-03); nunca `double` |
| `DescripcionLinea` | `String valor` (sin espacios al inicio ni al final) | 3–200 caracteres medidos sin espacios al inicio ni al final; solo espacios = vacía (RN-12) → `LINEA_DATOS_INVALIDOS` |
| `Cantidad` | `int valor` | 1–9 999 (RN-12) → `LINEA_DATOS_INVALIDOS` |
| `PrecioUnitario` | `Dinero` | > 0 → `LINEA_DATOS_INVALIDOS`; escala ≤ 2 tras `stripTrailingZeros` → si no, `PRECIO_DECIMALES_EXCEDIDOS`; sin redondeo (RN-12) |
| `Motivo` | `String valor` (sin espacios al inicio ni al final) | Ausente o solo espacios → `MOTIVO_REQUERIDO`; longitud 10–500 → si no, `TEXTO_LONGITUD_INVALIDA` (RN-09) |
| `Comentario` | `Optional<String>` | ≤ 500 caracteres sin espacios al inicio ni al final → si no, `TEXTO_LONGITUD_INVALIDA` (RN-09) |
| `ClaveIdempotencia` | `String valor` | 1–100 caracteres |

### Enums

- `EstadoPedido`: `BORRADOR`, `ENVIADO`, `EN_APROBACION`, `APROBADO`, `RECHAZADO`, `CANCELADO`.
  `esFinal()` es verdadero para los tres últimos (RN-08).
- `NivelAprobacion`: `JEFE` (orden 1), `GERENTE` (orden 2).
- `Rol`: `SOLICITANTE`, `APROBADOR`, `AUDITOR`, `ADMINISTRADOR` (constitución VI, v1.1.0).
  `ADMINISTRADOR` no tiene facultades en esta feature.
- `AccionPedido`: `REGISTRAR`, `MODIFICAR`, `ENVIAR`, `DETERMINAR_RUTA`, `APROBAR`, `RECHAZAR`,
  `ANULAR`.
- `Decision`: `APROBADO`, `RECHAZADO`.
- `CodigoError`: los códigos de la spec más los técnicos de R6 (`SOLICITUD_INVALIDA`,
  `PEDIDO_NO_ENCONTRADO`, `IDEMPOTENCIA_CONFLICTO`, `PRECONDICION_REQUERIDA`, `NO_AUTENTICADO`,
  `ERROR_INTERNO`).

### Entidades y agregado

**`Pedido`** (raíz del agregado)

| Atributo | Tipo | Notas |
|----------|------|-------|
| `id` | `UUID` | Identidad interna |
| `numero` | `NumeroPedido` | Único (FR-003) |
| `creador` | `UsuarioId` | |
| `estado` | `EstadoPedido` | |
| `lineas` | `List<LineaPedido>` | 1–50 (RN-01) |
| `montoTotal` | `Dinero` | Σ subtotales; ≤ S/ 50 000.00 (RN-13) |
| `flujo` | `FlujoAprobacion` | `null` hasta el envío |
| `fechaRegistro`, `fechaEnvio`, `fechaUltimaAccion` | `Instant` (UTC) | |
| `version` | `long` | Bloqueo optimista (R8) |

Comportamiento: cada método valida, cambia el estado y devuelve las `RegistroAuditoria` que
produjo.

| Método | Precondiciones (código si falla) | Efecto |
|--------|-----------------------------------|--------|
| `registrar(actor, lineas, numero, ahora)` (fábrica) | Rol `SOLICITANTE` (`ROL_NO_AUTORIZADO`); RN-01, RN-12, RN-13 | `BORRADOR`; entrada `REGISTRAR` |
| `modificar(actor, lineas, ahora)` | Creador (`PEDIDO_NO_PERTENECE_AL_USUARIO`); `BORRADOR` (`PEDIDO_NO_EDITABLE`); RN-01, RN-12, RN-13 | Reemplaza las líneas y recalcula el total; entrada `MODIFICAR` con el antes y el después (FR-017) |
| `enviar(actor, lineaJerarquica, ahora)` | Creador; `BORRADOR` (`PEDIDO_TRANSICION_INVALIDA`); RN-01, RN-12, RN-13; RN-11 (`RUTA_APROBACION_INCOMPLETA`), todo **antes** de salir de `BORRADOR` (FR-006) | `BORRADOR → ENVIADO → EN_APROBACION`; fija el `FlujoAprobacion` (RN-04, RN-05, RN-07); entradas `ENVIAR` y `DETERMINAR_RUTA` (actor `SISTEMA`) |
| `aprobar(actor, comentario, ahora)` | Precedencia de R7; rol `APROBADOR` | Registra la `Aprobacion`. Si queda nivel, sigue `EN_APROBACION` con el Gerente pendiente; si no, `APROBADO`. Entrada `APROBAR` |
| `rechazar(actor, motivo, ahora)` | Precedencia de R7; `Motivo` válido | `RECHAZADO` (final, RN-08); entrada `RECHAZAR` |
| `anular(actor, motivo, ahora)` | Creador; estado `BORRADOR` o `EN_APROBACION` (`PEDIDO_TRANSICION_INVALIDA`); `Motivo` válido | `CANCELADO`; entrada `ANULAR` |
| `puedeConsultar(actor)` | — | R18 (FR-020, FR-021) |

**`LineaPedido`** (entidad interna): `posicion` (1..n), `DescripcionLinea`, `Cantidad`,
`PrecioUnitario`, `subtotal = cantidad × precio` (escala 2, exacto; no requiere redondeo).

**`FlujoAprobacion`** (value object, fijo al enviar, RN-04): lista ordenada de
`NivelAsignado(nivel, aprobador: UsuarioId)` más las decisiones registradas.
- `nivelPendiente()`: el primer nivel sin decisión.
- `aprobadorPendiente()`: el aprobador asignado a ese nivel.
- `haDecidido(usuario)`: verdadero si el usuario ya decidió sobre algún nivel.

**`Aprobacion`**: `nivel`, `aprobador`, `Decision`, texto (comentario o motivo), `instante`.

**`PoliticaAprobacion`** (servicio de dominio, sin estado):
- `UMBRAL_GERENTE = 5000.00`.
- `nivelesRequeridos(monto)`: `[JEFE]` si monto ≤ 5 000.00; `[JEFE, GERENTE]` si es mayor
  (RN-05).
- `asignar(lineaJerarquica, niveles)`: recorre los superiores del Solicitante (sin incluirlo a él)
  de abajo hacia arriba.
  - Asigna `JEFE` a la primera persona con rol Jefe.
  - Si se requiere, asigna `GERENTE` a la primera persona con rol Gerente **por encima** de ese
    Jefe (RN-07).
  - Si falta alguno, lanza `RUTA_APROBACION_INCOMPLETA` (RN-11).
  - Un Gerente nunca queda asignado al nivel Jefe.

**`LineaJerarquica`**: lista ordenada de `MiembroOrganigrama(UsuarioId id, String nombre,
Set<NivelAprobacion> rolesAprobacion)`, del superior inmediato hacia la cima. La entrega
`OrganigramaPort`.

**`RegistroAuditoria`**: `pedidoId`, `AccionPedido`, `actor` (`UsuarioId` o `SISTEMA`),
`instante`, `estadoOrigen` (nulo en `REGISTRAR`), `estadoDestino`, `texto` (motivo o comentario),
`CambioLineas` (antes y después, solo en `MODIFICAR`).

### Máquina de estados

Coincide con el diagrama y la tabla de transiciones de la spec:

```mermaid
stateDiagram-v2
    [*] --> BORRADOR : registrar
    BORRADOR --> BORRADOR : modificar
    BORRADOR --> ENVIADO : enviar (tras validar RN-01/11/12/13)
    ENVIADO --> EN_APROBACION : DETERMINAR_RUTA (SISTEMA, misma transacción)
    EN_APROBACION --> EN_APROBACION : aprobar JEFE con GERENTE requerido
    EN_APROBACION --> APROBADO : aprobar último nivel
    EN_APROBACION --> RECHAZADO : rechazar
    BORRADOR --> CANCELADO : anular
    EN_APROBACION --> CANCELADO : anular
```

Cualquier otra combinación de acción y estado devuelve `PEDIDO_TRANSICION_INVALIDA`, salvo
modificar fuera de `BORRADOR`, que devuelve `PEDIDO_NO_EDITABLE` (RN-02, RN-08).

## 3. Puertos

**Entrada** (`application.port.in`, una clase de caso de uso por puerto):
- `RegistrarPedidoUseCase`, `ModificarPedidoUseCase`, `EnviarPedidoUseCase`,
  `AprobarPedidoUseCase`, `RechazarPedidoUseCase` y `AnularPedidoUseCase`.
- `ConsultarMisPedidosUseCase`, `ConsultarBandejaUseCase`, `ConsultarDetallePedidoUseCase` y
  `ConsultarHistorialPedidoUseCase`.

**Salida** (`application.port.out`):

| Puerto | Responsabilidad | Adaptador |
|--------|-----------------|-----------|
| `PedidoRepositoryPort` | Cargar por número (con versión) y guardar el agregado | `PedidoPersistenceAdapter` (JPA) |
| `HistorialPedidoPort` | Agregar entradas y leerlas paginadas | `HistorialPersistenceAdapter` (JPA, solo inserción) |
| `ConsultaPedidosPort` | Proyecciones de solo lectura: mis pedidos y bandeja | `ConsultaPedidosJpaAdapter` |
| `NumeroPedidoPort` | Siguiente `NumeroPedido` | `NumeroPedidoSequenceAdapter` |
| `SolicitudRegistroPort` | Idempotencia (R9) | `SolicitudRegistroPersistenceAdapter` |
| `OrganigramaPort` | `LineaJerarquica` de un usuario | `OrganigramaJdbcAdapter` (réplica, R3) |

En las pruebas de casos de uso se usan fakes en memoria (`InMemoryPedidoRepositoryAdapter`,
`InMemoryOrganigramaAdapter`, etc.) o Mockito. La hora se inyecta con `java.time.Clock`.

## 4. Modelo relacional (PostgreSQL 16, Flyway)

```mermaid
erDiagram
    PEDIDO ||--|{ LINEA_PEDIDO : contiene
    PEDIDO ||--o{ APROBACION : "nivel asignado"
    PEDIDO ||--|{ REGISTRO_AUDITORIA : historial
    PEDIDO ||--o| SOLICITUD_REGISTRO : "creado por"
    USUARIO ||--o{ USUARIO : "superior de"
    USUARIO ||--o{ USUARIO_ROL_APROBACION : tiene

    PEDIDO {
        uuid id PK
        varchar numero UK "PED-yyyy-nnnnnn"
        varchar creador_id
        varchar estado "CHECK en EstadoPedido"
        numeric monto_total "numeric(9,2)"
        char moneda "PEN"
        varchar nivel_pendiente "JEFE|GERENTE|null"
        varchar aprobador_pendiente_id "desnormalizado (R13)"
        timestamptz fecha_registro
        timestamptz fecha_envio
        timestamptz fecha_ultima_accion
        bigint version
    }
    LINEA_PEDIDO {
        uuid pedido_id FK
        int posicion "PK (pedido_id, posicion)"
        varchar descripcion "<= 200"
        int cantidad "1..9999"
        numeric precio_unitario "numeric(9,2) > 0"
        numeric subtotal "numeric(9,2)"
    }
    APROBACION {
        uuid pedido_id FK
        varchar nivel "PK (pedido_id, nivel)"
        smallint orden
        varchar aprobador_id
        varchar decision "APROBADO|RECHAZADO|null"
        varchar texto "<= 500"
        timestamptz instante
    }
    REGISTRO_AUDITORIA {
        bigint id PK "identity"
        uuid pedido_id FK
        varchar accion
        varchar actor_id "o SISTEMA"
        timestamptz instante
        varchar estado_origen
        varchar estado_destino
        varchar texto
        jsonb detalle "antes/después en MODIFICAR"
    }
    SOLICITUD_REGISTRO {
        varchar usuario_id "UK (usuario_id, clave)"
        varchar clave
        varchar hash_contenido "SHA-256"
        uuid pedido_id FK
        jsonb respuesta
        timestamptz instante
    }
    USUARIO {
        varchar id PK "= sub del JWT"
        varchar nombre
        varchar superior_id FK
    }
    USUARIO_ROL_APROBACION {
        varchar usuario_id FK
        varchar rol "JEFE|GERENTE"
    }
```

Esquemas:
- `pedidos`: `pedido`, `linea_pedido`, `aprobacion`, `registro_auditoria`, `solicitud_registro`
  y la secuencia `numero_pedido_seq`.
- `organigrama`: `usuario`, `usuario_rol_aprobacion`. La aplicación solo puede leerlas.

Índices y restricciones:
- `pedido(numero)` es único.
- Bandeja: índice parcial `pedido(aprobador_pendiente_id, fecha_envio) WHERE estado = 'EN_APROBACION'`.
- "Mis pedidos": `pedido(creador_id, fecha_registro DESC)` y `pedido(creador_id, estado, fecha_registro DESC)`.
- Historial: `registro_auditoria(pedido_id, instante, id)`.
- `solicitud_registro(usuario_id, clave)` es único.
- `registro_auditoria`: `REVOKE UPDATE, DELETE` y un trigger `BEFORE UPDATE OR DELETE` que lanza
  una excepción (R12).
- Los `CHECK` de la base de datos refuerzan los rangos (cantidad, precio > 0, total ≤ 50000.00)
  como última barrera; la fuente de las reglas es el dominio.

Mapeo: entidades JPA (`PedidoJpaEntity`, `LineaPedidoJpaEntity`, `AprobacionJpaEntity`,
`RegistroAuditoriaJpaEntity`, …) con `@Version` en `PedidoJpaEntity`. Un mapper explícito
convierte entre entidad y dominio, y las entidades no salen de
`..infrastructure..persistence..` (Principio III).
