# Contratos de la feature 001

La fuente de verdad del contrato es **`api/openapi/pedidos-v1.yaml`**. La constitución exige
que el contrato tenga una ubicación única (`api/openapi/`), así que esta carpeta no guarda una
copia.

| Operación | Método y ruta (`/api/v1`) | `operationId` |
|-----------|---------------------------|---------------|
| Registrar pedido | `POST /pedidos` (`Idempotency-Key`) | `registrarPedido` |
| Mis pedidos | `GET /pedidos?estado=&page=&size=` | `consultarMisPedidos` |
| Detalle | `GET /pedidos/{numeroPedido}` | `consultarDetallePedido` |
| Modificar líneas | `PUT /pedidos/{numeroPedido}` (`If-Match`) | `modificarPedido` |
| Enviar | `POST /pedidos/{numeroPedido}/envio` (`If-Match`) | `enviarPedido` |
| Aprobar | `POST /pedidos/{numeroPedido}/aprobacion` (`If-Match`) | `aprobarPedido` |
| Rechazar | `POST /pedidos/{numeroPedido}/rechazo` (`If-Match`) | `rechazarPedido` |
| Anular | `POST /pedidos/{numeroPedido}/anulacion` (`If-Match`) | `anularPedido` |
| Historial | `GET /pedidos/{numeroPedido}/historial?page=&size=` | `consultarHistorialPedido` |
| Bandeja | `GET /bandeja?page=&size=` | `consultarBandeja` |

En el pipeline, Spectral valida el contrato y `oasdiff breaking` detecta cambios incompatibles
respecto a `main`.
