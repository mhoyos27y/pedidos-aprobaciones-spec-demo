package pe.pedidosaprobaciones.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.ValidationReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verifica el riesgo R14: el validador carga el contrato OpenAPI 3.1 y valida respuestas con sus
 * construcciones 3.1 ({@code type: [x, 'null']}, {@code const}).
 */
@DisplayName("Contrato OpenAPI 3.1: el validador de pruebas de contrato lo soporta (R14)")
class OpenApiContractSupportTest {

  private static final String ITEM_VALIDO =
      """
      {"items":[{"numero":"PED-2026-000001","solicitante":{"id":"ana","nombre":"Ana"},
      "fechaEnvio":"2026-12-06T10:00:00Z","montoTotal":8000.00,"nivel":"JEFE","version":"\\"3\\""}],
      "page":{"number":0,"size":20,"totalElements":1,"totalPages":1}}
      """;

  @Test
  @DisplayName("una respuesta de la bandeja que cumple el contrato es válida")
  void given_respuestaConforme_when_validar_then_sinErrores() {
    ValidationReport reporte = validarBandeja(ITEM_VALIDO);

    assertThat(reporte.getMessages()).isEmpty();
  }

  @Test
  @DisplayName("una respuesta de la bandeja sin el campo obligatorio version es inválida")
  void given_respuestaSinVersion_when_validar_then_error() {
    ValidationReport reporte =
        validarBandeja(ITEM_VALIDO.replace(",\"version\":\"\\\"3\\\"\"", ""));

    assertThat(reporte.hasErrors()).isTrue();
  }

  @Test
  @DisplayName("un Problem Details con un código fuera del enum es inválido")
  void given_problemDetailConCodigoDesconocido_when_validar_then_error() {
    SimpleRequest peticion =
        SimpleRequest.Builder.get("/api/v1/bandeja")
            .withHeader("Authorization", "Bearer x")
            .build();
    SimpleResponse respuesta =
        SimpleResponse.Builder.status(403)
            .withContentType("application/problem+json")
            .withBody(
                "{\"type\":\"urn:x\",\"title\":\"Forbidden\",\"status\":403,"
                    + "\"codigo\":\"NO_EXISTE\"}")
            .build();

    assertThat(OpenApiContractSupport.validador().validate(peticion, respuesta).hasErrors())
        .isTrue();
  }

  private static ValidationReport validarBandeja(String cuerpo) {
    Request peticion =
        SimpleRequest.Builder.get("/api/v1/bandeja")
            .withHeader("Authorization", "Bearer x")
            .build();
    SimpleResponse respuesta =
        SimpleResponse.Builder.ok()
            .withContentType("application/json")
            .withBody(cuerpo.replace("\n", ""))
            .build();
    return OpenApiContractSupport.validador().validate(peticion, respuesta);
  }
}
