package pe.pedidosaprobaciones.shared.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.shared.infrastructure.web.ProblemDetails;
import tools.jackson.databind.json.JsonMapper;

/** 403 con Problem Details y código {@code ROL_NO_AUTORIZADO} (research R4). */
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

  private final JsonMapper jsonMapper;

  public ProblemDetailAccessDeniedHandler(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
      throws IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    jsonMapper.writeValue(
        response.getOutputStream(),
        ProblemDetails.cuerpo(
            CodigoError.ROL_NO_AUTORIZADO,
            "El rol del usuario no permite esta operación",
            request.getRequestURI()));
  }
}
