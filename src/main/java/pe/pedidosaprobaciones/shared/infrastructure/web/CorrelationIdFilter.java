package pe.pedidosaprobaciones.shared.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propaga o genera {@code X-Correlation-Id}, lo pone en el MDC para los logs y lo devuelve en la
 * respuesta (Principio VII, research R17). Corre antes de la seguridad para que los 401/403 también
 * lo lleven.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

  public static final String CABECERA = "X-Correlation-Id";
  public static final String MDC_CLAVE = "correlationId";

  private static final Pattern VALIDO = Pattern.compile("^[A-Za-z0-9._-]{1,100}$");

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String recibido = request.getHeader(CABECERA);
    String correlationId =
        recibido != null && VALIDO.matcher(recibido).matches()
            ? recibido
            : UUID.randomUUID().toString();
    MDC.put(MDC_CLAVE, correlationId);
    response.setHeader(CABECERA, correlationId);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_CLAVE);
    }
  }
}
