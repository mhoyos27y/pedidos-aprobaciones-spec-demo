package pe.pedidosaprobaciones.shared.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static pe.pedidosaprobaciones.support.JwtTestSupport.solicitante;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.support.PruebaIntegracion;

@PruebaIntegracion
@DisplayName("Traducción de errores a Problem Details RFC 9457 (research R6)")
class ProblemDetailExceptionHandlerTest {

  /** Estados HTTP esperados por código (research R6). Se mantiene aquí, aparte del código. */
  private static final Map<CodigoError, Integer> ESTADO_ESPERADO = new EnumMap<>(CodigoError.class);

  static {
    for (CodigoError codigo :
        new CodigoError[] {
          CodigoError.SOLICITUD_INVALIDA,
          CodigoError.PEDIDO_CANTIDAD_LINEAS_INVALIDA,
          CodigoError.LINEA_DATOS_INVALIDOS,
          CodigoError.PRECIO_DECIMALES_EXCEDIDOS,
          CodigoError.PEDIDO_MONTO_MAXIMO_EXCEDIDO,
          CodigoError.MOTIVO_REQUERIDO,
          CodigoError.TEXTO_LONGITUD_INVALIDA
        }) {
      ESTADO_ESPERADO.put(codigo, 400);
    }
    ESTADO_ESPERADO.put(CodigoError.NO_AUTENTICADO, 401);
    ESTADO_ESPERADO.put(CodigoError.ROL_NO_AUTORIZADO, 403);
    ESTADO_ESPERADO.put(CodigoError.PEDIDO_NO_PERTENECE_AL_USUARIO, 403);
    ESTADO_ESPERADO.put(CodigoError.APROBACION_AUTOAPROBACION_PROHIBIDA, 403);
    ESTADO_ESPERADO.put(CodigoError.APROBADOR_NO_ASIGNADO, 403);
    ESTADO_ESPERADO.put(CodigoError.PEDIDO_NO_ENCONTRADO, 404);
    ESTADO_ESPERADO.put(CodigoError.PEDIDO_NO_EDITABLE, 409);
    ESTADO_ESPERADO.put(CodigoError.PEDIDO_TRANSICION_INVALIDA, 409);
    ESTADO_ESPERADO.put(CodigoError.APROBACION_NIVEL_NO_HABILITADO, 409);
    ESTADO_ESPERADO.put(CodigoError.PEDIDO_MODIFICADO_CONCURRENTEMENTE, 409);
    ESTADO_ESPERADO.put(CodigoError.IDEMPOTENCIA_CONFLICTO, 409);
    ESTADO_ESPERADO.put(CodigoError.RUTA_APROBACION_INCOMPLETA, 422);
    ESTADO_ESPERADO.put(CodigoError.PRECONDICION_REQUERIDA, 428);
    ESTADO_ESPERADO.put(CodigoError.ERROR_INTERNO, 500);
  }

  @Autowired private MockMvc mockMvc;

  static Stream<Arguments> codigos() {
    return Stream.of(CodigoError.values())
        .map(codigo -> Arguments.of(codigo, ESTADO_ESPERADO.get(codigo)));
  }

  @Test
  @DisplayName("todos los códigos de error tienen un estado HTTP definido")
  void given_todosLosCodigos_when_revisarTabla_then_ningunoFalta() {
    org.assertj.core.api.Assertions.assertThat(ESTADO_ESPERADO.keySet())
        .containsExactlyInAnyOrder(CodigoError.values());
  }

  @ParameterizedTest(name = "{0} → {1}")
  @MethodSource("codigos")
  @DisplayName("cada código de negocio se traduce a su estado con Problem Details")
  void given_reglaDeNegocioViolada_when_responder_then_problemDetailConCodigo(
      CodigoError codigo, int estado) throws Exception {
    mockMvc
        .perform(get("/api/v1/_sonda/errores/" + codigo.name()).with(solicitante("ana")))
        .andExpect(status().is(estado))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type").value("urn:pedidosaprobaciones:problema:" + codigo.name()))
        .andExpect(jsonPath("$.status").value(estado))
        .andExpect(jsonPath("$.title").isNotEmpty())
        .andExpect(jsonPath("$.codigo").value(codigo.name()))
        .andExpect(jsonPath("$.correlationId").isNotEmpty())
        .andExpect(jsonPath("$.instance").value("/api/v1/_sonda/errores/" + codigo.name()));
  }

  @Test
  @DisplayName("un JSON mal formado devuelve 400 SOLICITUD_INVALIDA")
  void given_jsonMalFormado_when_enviar_then_solicitudInvalida() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/_sonda/lineas")
                .with(solicitante("ana"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lineas\": ["))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
  }

  @Test
  @DisplayName("una cantidad no entera en una línea devuelve 400 LINEA_DATOS_INVALIDOS (US1-7)")
  void given_cantidadNoEntera_when_enviar_then_lineaDatosInvalidos() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/_sonda/lineas")
                .with(solicitante("ana"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"lineas\":[{\"descripcion\":\"Lápices\",\"cantidad\":1.5,"
                        + "\"precioUnitario\":2.00}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("LINEA_DATOS_INVALIDOS"))
        .andExpect(jsonPath("$.errores[0].campo").value("lineas[0].cantidad"));
  }

  @Test
  @DisplayName("un texto en lugar de número en una línea devuelve 400 LINEA_DATOS_INVALIDOS")
  void given_precioNoNumerico_when_enviar_then_lineaDatosInvalidos() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/_sonda/lineas")
                .with(solicitante("ana"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"lineas\":[{\"descripcion\":\"Lápices\",\"cantidad\":1},"
                        + "{\"descripcion\":\"Hojas\",\"cantidad\":2,"
                        + "\"precioUnitario\":\"abc\"}]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("LINEA_DATOS_INVALIDOS"))
        .andExpect(jsonPath("$.errores[0].campo").value("lineas[1].precioUnitario"));
  }

  @Test
  @DisplayName("un conflicto de bloqueo optimista devuelve 409 PEDIDO_MODIFICADO_CONCURRENTEMENTE")
  void given_conflictoDeVersion_when_responder_then_409() throws Exception {
    mockMvc
        .perform(get("/api/v1/_sonda/concurrencia").with(solicitante("ana")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.codigo").value("PEDIDO_MODIFICADO_CONCURRENTEMENTE"));
  }

  @Test
  @DisplayName("sin cabecera If-Match devuelve 428 PRECONDICION_REQUERIDA")
  void given_sinIfMatch_when_responder_then_428() throws Exception {
    mockMvc
        .perform(get("/api/v1/_sonda/if-match").with(solicitante("ana")))
        .andExpect(status().is(428))
        .andExpect(jsonPath("$.codigo").value("PRECONDICION_REQUERIDA"));
  }

  @Test
  @DisplayName("sin otra cabecera obligatoria (Idempotency-Key) devuelve 400 SOLICITUD_INVALIDA")
  void given_sinIdempotencyKey_when_responder_then_400() throws Exception {
    mockMvc
        .perform(get("/api/v1/_sonda/idempotencia").with(solicitante("ana")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
  }

  @Test
  @DisplayName("un error inesperado devuelve 500 ERROR_INTERNO sin exponer detalles internos")
  void given_errorInesperado_when_responder_then_500SinDetalles() throws Exception {
    mockMvc
        .perform(get("/api/v1/_sonda/inesperado").with(solicitante("ana")))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
        .andExpect(
            jsonPath("$.detail")
                .value(
                    org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("internos"))));
  }
}
