package pe.pedidosaprobaciones.shared.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.shared.infrastructure.web.ProblemDetails;
import tools.jackson.databind.json.JsonMapper;

/** 401 con Problem Details y código {@code NO_AUTENTICADO}. Nunca registra el token. */
public class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final JsonMapper jsonMapper;

  public ProblemDetailAuthenticationEntryPoint(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
      throws IOException {
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setHeader("WWW-Authenticate", "Bearer");
    jsonMapper.writeValue(
        response.getOutputStream(),
        ProblemDetails.cuerpo(
            CodigoError.NO_AUTENTICADO,
            "Se requiere un token JWT válido",
            request.getRequestURI()));
  }
}
