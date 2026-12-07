package pe.pedidosaprobaciones.shared.infrastructure.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.exception.ReglaNegocioException;
import pe.pedidosaprobaciones.shared.infrastructure.web.ProblemDetails.ErrorCampo;
import tools.jackson.core.JacksonException;

/**
 * Traduce excepciones a Problem Details RFC 9457 con {@code codigo} de negocio (research R6).
 *
 * <p>Los logs solo registran el código y el estado: nunca el cuerpo de la petición, motivos,
 * comentarios ni cabeceras (Principio VII).
 */
@RestControllerAdvice
public class ProblemDetailExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailExceptionHandler.class);

  private static final String CABECERA_IF_MATCH = "If-Match";

  @ExceptionHandler(ReglaNegocioException.class)
  ResponseEntity<Map<String, Object>> reglaDeNegocio(
      ReglaNegocioException e, HttpServletRequest request) {
    HttpStatus estado = ProblemDetails.estado(e.codigo());
    return responder(estado, e.codigo(), e.getMessage(), request, List.of());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<Map<String, Object>> cuerpoIlegible(
      HttpMessageNotReadableException e, HttpServletRequest request) {
    if (e.getMostSpecificCause() instanceof JacksonException jackson
        && !jackson.getPath().isEmpty()) {
      String campo = ruta(jackson.getPath());
      CodigoError codigo =
          campo.startsWith("lineas[") && campo.contains("].")
              ? CodigoError.LINEA_DATOS_INVALIDOS
              : CodigoError.SOLICITUD_INVALIDA;
      return responder(
          HttpStatus.BAD_REQUEST,
          codigo,
          "Valor con un tipo no válido en " + campo,
          request,
          List.of(new ErrorCampo(campo, "tipo de dato no válido")));
    }
    return responder(
        HttpStatus.BAD_REQUEST,
        CodigoError.SOLICITUD_INVALIDA,
        "El cuerpo de la solicitud no es un JSON válido",
        request,
        List.of());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, Object>> argumentoInvalido(
      MethodArgumentNotValidException e, HttpServletRequest request) {
    List<ErrorCampo> errores =
        e.getBindingResult().getFieldErrors().stream()
            .map(error ->
                new ErrorCampo(error.getField(), String.valueOf(error.getDefaultMessage())))
            .toList();
    return responder(
        HttpStatus.BAD_REQUEST,
        CodigoError.SOLICITUD_INVALIDA,
        "La solicitud no cumple el contrato",
        request,
        errores);
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  ResponseEntity<Map<String, Object>> parametroInvalido(
      HandlerMethodValidationException e, HttpServletRequest request) {
    return responder(
        HttpStatus.BAD_REQUEST,
        CodigoError.SOLICITUD_INVALIDA,
        "Parámetros de la solicitud no válidos",
        request,
        List.of());
  }

  @ExceptionHandler(MissingRequestHeaderException.class)
  ResponseEntity<Map<String, Object>> cabeceraFaltante(
      MissingRequestHeaderException e, HttpServletRequest request) {
    if (CABECERA_IF_MATCH.equalsIgnoreCase(e.getHeaderName())) {
      return responder(
          HttpStatus.PRECONDITION_REQUIRED,
          CodigoError.PRECONDICION_REQUERIDA,
          "Falta la cabecera If-Match con la versión del pedido",
          request,
          List.of());
    }
    return responder(
        HttpStatus.BAD_REQUEST,
        CodigoError.SOLICITUD_INVALIDA,
        "Falta la cabecera obligatoria " + e.getHeaderName(),
        request,
        List.of());
  }

  @ExceptionHandler({
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class
  })
  ResponseEntity<Map<String, Object>> parametroFaltanteOMalFormado(
      Exception e, HttpServletRequest request) {
    return responder(
        HttpStatus.BAD_REQUEST,
        CodigoError.SOLICITUD_INVALIDA,
        "Parámetro de la solicitud ausente o no válido",
        request,
        List.of());
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  ResponseEntity<Map<String, Object>> conflictoDeVersion(
      OptimisticLockingFailureException e, HttpServletRequest request) {
    return responder(
        HttpStatus.CONFLICT,
        CodigoError.PEDIDO_MODIFICADO_CONCURRENTEMENTE,
        "El pedido fue modificado por otra operación; vuelva a consultarlo",
        request,
        List.of());
  }

  @ExceptionHandler(NoResourceFoundException.class)
  ResponseEntity<Map<String, Object>> rutaInexistente(
      NoResourceFoundException e, HttpServletRequest request) {
    return responder(
        HttpStatus.NOT_FOUND,
        CodigoError.SOLICITUD_INVALIDA,
        "La ruta solicitada no existe",
        request,
        List.of());
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<Map<String, Object>> metodoNoSoportado(
      HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
    return responder(
        HttpStatus.METHOD_NOT_ALLOWED,
        CodigoError.SOLICITUD_INVALIDA,
        "Método HTTP no soportado en esta ruta",
        request,
        List.of());
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  ResponseEntity<Map<String, Object>> tipoDeContenidoNoSoportado(
      HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
    return responder(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        CodigoError.SOLICITUD_INVALIDA,
        "Tipo de contenido no soportado; use application/json",
        request,
        List.of());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Map<String, Object>> inesperado(Exception e, HttpServletRequest request) {
    LOG.error("Error inesperado en {} {}", request.getMethod(), request.getRequestURI(), e);
    return responder(
        HttpStatus.INTERNAL_SERVER_ERROR,
        CodigoError.ERROR_INTERNO,
        "Error interno; informe el correlationId",
        request,
        List.of());
  }

  private static ResponseEntity<Map<String, Object>> responder(
      HttpStatus estado,
      CodigoError codigo,
      String detalle,
      HttpServletRequest request,
      List<ErrorCampo> errores) {
    if (estado.is4xxClientError()) {
      LOG.info("Solicitud rechazada: codigo={} estado={}", codigo, estado.value());
    }
    return ResponseEntity.status(estado)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(ProblemDetails.cuerpo(estado, codigo, detalle, request.getRequestURI(), errores));
  }

  /** Ruta legible de un campo JSON: {@code lineas[1].precioUnitario}. */
  private static String ruta(List<JacksonException.Reference> referencias) {
    StringBuilder ruta = new StringBuilder();
    for (JacksonException.Reference referencia : referencias) {
      if (referencia.getPropertyName() != null) {
        if (!ruta.isEmpty()) {
          ruta.append('.');
        }
        ruta.append(referencia.getPropertyName());
      } else if (referencia.getIndex() >= 0) {
        ruta.append('[').append(referencia.getIndex()).append(']');
      }
    }
    return ruta.toString();
  }
}
