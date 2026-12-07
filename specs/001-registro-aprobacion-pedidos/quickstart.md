# Quickstart: Registro y aprobación de pedidos

Guía para comprobar de punta a punta que la feature funciona. Contrato:
`api/openapi/pedidos-v1.yaml`. Modelo: [data-model.md](./data-model.md).

## Requisitos

- Java 25 (el Gradle Wrapper descarga Gradle).
- Docker y Docker Compose.
- `curl` y `jq`.

## 1. Build y pruebas

```bash
./gradlew build          # genera el código OpenAPI, ejecuta las pruebas, JaCoCo, ArchUnit, Spotless, Checkstyle y SpotBugs
./gradlew performanceTest  # SC-008: p95 < 1 s con 10 000 pedidos (Testcontainers)
```

Resultado esperado: `BUILD SUCCESSFUL`, sin código generado bajo `src/main/java`, con cobertura
≥ 90 % en `domain`/`application` y ≥ 80 % global.

## 2. Levantar el entorno local

```bash
docker compose up -d --build   # app + PostgreSQL 16 + Keycloak (realm "pedidos" importado)
curl -s localhost:8080/actuator/health/readiness | jq .status   # "UP"
```

El perfil `local` siembra este organigrama, con los mismos ids que los usuarios del realm:

| Usuario | Rol del token | Rol en el organigrama | Superior |
|---------|---------------|-----------------------|----------|
| `ana` | SOLICITANTE | — | `luis` |
| `luis` | APROBADOR | JEFE | `marta` |
| `carla` | APROBADOR, SOLICITANTE | JEFE | `luis` |
| `marta` | APROBADOR | GERENTE | — |
| `sofia` | AUDITOR | — | — |
| `pedro` | SOLICITANTE | — (sin Jefe en su línea) | — |

Para obtener un token (solo en local; la contraseña de todos los usuarios es `local`):

```bash
token() { curl -s -d grant_type=password -d client_id=pedidos-local \
  -d username="$1" -d password=local \
  localhost:8081/realms/pedidos/protocol/openid-connect/token | jq -r .access_token; }
ANA=$(token ana); LUIS=$(token luis); MARTA=$(token marta); SOFIA=$(token sofia); CARLA=$(token carla)
API=localhost:8080/api/v1
```

## 3. Recorrido de monto alto (US1 → US2 → US3 → US6)

```bash
# Registrar (FR-001, FR-005). Total 8 000.00, que requiere Jefe y Gerente.
R=$(curl -si -X POST $API/pedidos -H "Authorization: Bearer $ANA" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-001' \
  -d '{"lineas":[{"descripcion":"Laptops","cantidad":4,"precioUnitario":2000.00}]}')
NUM=$(echo "$R" | sed -n '/^{/p' | jq -r .numero)          # PED-2026-000001, estado BORRADOR
V=$(echo "$R" | sed -n '/^{/p' | jq -r .version)            # versión para If-Match (SC-001: sin GET intermedio)
# Versión del pedido tal como aparece en la bandeja del aprobador (SC-002: sin GET intermedio)
version_en_bandeja() { curl -s $API/bandeja -H "Authorization: Bearer $1" | jq -r --arg n "$NUM" '.items[]|select(.numero==$n).version'; }

# Repetir la misma solicitud devuelve el mismo pedido; no se crea otro (FR-005)

# Enviar: queda EN_APROBACION, pendiente del JEFE luis
curl -s -X POST $API/pedidos/$NUM/envio -H "Authorization: Bearer $ANA" -H "If-Match: $V" | jq '{estado,nivelPendiente}'

# Bandeja del Jefe y aprobación con comentario: sigue EN_APROBACION, pendiente del GERENTE
V=$(version_en_bandeja $LUIS)
curl -s -X POST $API/pedidos/$NUM/aprobacion -H "Authorization: Bearer $LUIS" -H "If-Match: $V" \
  -H 'Content-Type: application/json' -d '{"comentario":"Presupuesto confirmado"}' | jq '{estado,nivelPendiente}'

# El Gerente aprueba: APROBADO
V=$(version_en_bandeja $MARTA)
curl -s -X POST $API/pedidos/$NUM/aprobacion -H "Authorization: Bearer $MARTA" -H "If-Match: $V" | jq .estado

# El Auditor ve el historial: REGISTRAR, ENVIAR, DETERMINAR_RUTA, APROBAR (JEFE), APROBAR (GERENTE)
curl -s $API/pedidos/$NUM/historial -H "Authorization: Bearer $SOFIA" | jq '.items[] | {accion,actor,estadoOrigen,estadoDestino,texto}'
```

## 4. Comprobaciones de reglas

| Escenario | Petición | Resultado esperado |
|-----------|----------|--------------------|
| Umbral exacto (US3-6) | Pedido de 5 000.00, aprobado por `luis` | `APROBADO` sin Gerente |
| Precio con 3 decimales (RN-12) | `precioUnitario: 10.555` | 400 `PRECIO_DECIMALES_EXCEDIDOS` |
| Monto máximo (RN-13) | Total 50 000.01 | 400 `PEDIDO_MONTO_MAXIMO_EXCEDIDO` |
| Sin Jefe en la línea (RN-11) | `pedro` envía su pedido | 422 `RUTA_APROBACION_INCOMPLETA`; sigue `BORRADOR` |
| Autoaprobación (RN-06, R7) | `carla` registra y envía (queda asignado a `luis`) y luego intenta aprobarlo | 403 `APROBACION_AUTOAPROBACION_PROHIBIDA`; no aparece en su bandeja |
| Gerente antes que el Jefe (FR-008) | `marta` aprueba un pedido pendiente de Jefe | 409 `APROBACION_NIVEL_NO_HABILITADO` |
| Auditor intenta registrar | `POST /pedidos` con `SOFIA` | 403 `ROL_NO_AUTORIZADO` |
| `If-Match` desactualizado (RN-10) | Repetir una acción con el ETag anterior | 409 `PEDIDO_MODIFICADO_CONCURRENTEMENTE` |
| Rechazo con motivo corto (RN-09) | `{"motivo":"corto"}` | 400 `TEXTO_LONGITUD_INVALIDA` |
| Misma `Idempotency-Key` con otro contenido | Repetir `demo-001` con otras líneas | 409 `IDEMPOTENCIA_CONFLICTO` |

Todos los errores llegan como `application/problem+json`, con `codigo` y `correlationId`.

## 5. Limpieza

```bash
docker compose down -v
```
