package pe.pedidosaprobaciones.shared.infrastructure.web;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;

/**
 * Construye respuestas RFC 9457 con las extensiones del contrato ({@code codigo}, {@code
 * correlationId}, {@code errores}) y define el estado HTTP de cada código (research R6).
 */
public final class ProblemDetails {

  /** Prefijo del {@code type} de cada problema. */
  public static final String TIPO = "urn:pedidosaprobaciones:problema:";

  private static final Map<CodigoError, HttpStatus> ESTADOS = new EnumMap<>(CodigoError.class);

  static {
    for (CodigoError codigo :
        List.of(
            CodigoError.SOLICITUD_INVALIDA,
            CodigoError.PEDIDO_CANTIDAD_LINEAS_INVALIDA,
            CodigoError.LINEA_DATOS_INVALIDOS,
            CodigoError.PRECIO_DECIMALES_EXCEDIDOS,
            CodigoError.PEDIDO_MONTO_MAXIMO_EXCEDIDO,
            CodigoError.MOTIVO_REQUERIDO,
            CodigoError.TEXTO_LONGITUD_INVALIDA)) {
      ESTADOS.put(codigo, HttpStatus.BAD_REQUEST);
    }
    ESTADOS.put(CodigoError.NO_AUTENTICADO, HttpStatus.UNAUTHORIZED);
    for (CodigoError codigo :
        List.of(
            CodigoError.ROL_NO_AUTORIZADO,
            CodigoError.PEDIDO_NO_PERTENECE_AL_USUARIO,
            CodigoError.APROBACION_AUTOAPROBACION_PROHIBIDA,
            CodigoError.APROBADOR_NO_ASIGNADO)) {
      ESTADOS.put(codigo, HttpStatus.FORBIDDEN);
    }
    ESTADOS.put(CodigoError.PEDIDO_NO_ENCONTRADO, HttpStatus.NOT_FOUND);
    for (CodigoError codigo :
        List.of(
            CodigoError.PEDIDO_NO_EDITABLE,
            CodigoError.PEDIDO_TRANSICION_INVALIDA,
            CodigoError.APROBACION_NIVEL_NO_HABILITADO,
            CodigoError.PEDIDO_MODIFICADO_CONCURRENTEMENTE,
            CodigoError.IDEMPOTENCIA_CONFLICTO)) {
      ESTADOS.put(codigo, HttpStatus.CONFLICT);
    }
    ESTADOS.put(CodigoError.RUTA_APROBACION_INCOMPLETA, HttpStatus.UNPROCESSABLE_CONTENT);
    ESTADOS.put(CodigoError.PRECONDICION_REQUERIDA, HttpStatus.PRECONDITION_REQUIRED);
    ESTADOS.put(CodigoError.ERROR_INTERNO, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  private ProblemDetails() {}

  /** Detalle de un campo inválido. */
  public record ErrorCampo(String campo, String mensaje) {}

  /** Estado HTTP de un código (research R6). */
  public static HttpStatus estado(CodigoError codigo) {
    return ESTADOS.get(codigo);
  }

  /** Cuerpo con el estado por defecto del código. */
  public static Map<String, Object> cuerpo(CodigoError codigo, String detalle, String instancia) {
    return cuerpo(estado(codigo), codigo, detalle, instancia, List.of());
  }

  /** Cuerpo completo; el {@code correlationId} se toma del MDC. */
  public static Map<String, Object> cuerpo(
      HttpStatus estado,
      CodigoError codigo,
      String detalle,
      String instancia,
      List<ErrorCampo> errores) {
    Map<String, Object> cuerpo = new LinkedHashMap<>();
    cuerpo.put("type", TIPO + codigo.name());
    cuerpo.put("title", estado.getReasonPhrase());
    cuerpo.put("status", estado.value());
    if (detalle != null) {
      cuerpo.put("detail", detalle);
    }
    if (instancia != null) {
      cuerpo.put("instance", instancia);
    }
    cuerpo.put("codigo", codigo.name());
    String correlationId = MDC.get(CorrelationIdFilter.MDC_CLAVE);
    if (correlationId != null) {
      cuerpo.put("correlationId", correlationId);
    }
    if (!errores.isEmpty()) {
      cuerpo.put(
          "errores",
          errores.stream().map(e -> Map.of("campo", e.campo(), "mensaje", e.mensaje())).toList());
    }
    return cuerpo;
  }
}
