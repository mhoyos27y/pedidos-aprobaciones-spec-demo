package pe.pedidosaprobaciones.contract;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.mockmvc.OpenApiValidationMatchers;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * Valida peticiones y respuestas de MockMvc contra {@code api/openapi/pedidos-v1.yaml} (pruebas de
 * contrato, Principio II capa 4; research R14).
 */
public final class OpenApiContractSupport {

  public static final String CONTRATO = "api/openapi/pedidos-v1.yaml";

  private static final OpenApiInteractionValidator VALIDADOR =
      OpenApiInteractionValidator.createForSpecificationUrl(CONTRATO)
          .withBasePathOverride("/api/v1")
          .build();

  private OpenApiContractSupport() {}

  public static OpenApiInteractionValidator validador() {
    return VALIDADOR;
  }

  /** Uso: {@code mockMvc.perform(...).andExpect(OpenApiContractSupport.cumpleContrato())}. */
  public static ResultMatcher cumpleContrato() {
    return OpenApiValidationMatchers.openApi().isValid(VALIDADOR);
  }
}
