package pe.pedidosaprobaciones.shared.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@DisplayName("CorrelationIdFilter: propaga o genera X-Correlation-Id (Principio VII)")
class CorrelationIdFilterTest {

  private final CorrelationIdFilter filtro = new CorrelationIdFilter();

  @Test
  @DisplayName("propaga el X-Correlation-Id recibido a la respuesta y al MDC")
  void given_cabeceraValida_when_filtrar_then_sePropaga() throws Exception {
    MockHttpServletRequest peticion = new MockHttpServletRequest();
    peticion.addHeader("X-Correlation-Id", "abc-123");
    MockHttpServletResponse respuesta = new MockHttpServletResponse();
    AtomicReference<String> enMdc = new AtomicReference<>();

    filtro.doFilter(peticion, respuesta, cadenaQueCaptura(enMdc));

    assertThat(respuesta.getHeader("X-Correlation-Id")).isEqualTo("abc-123");
    assertThat(enMdc.get()).isEqualTo("abc-123");
    assertThat(MDC.get("correlationId")).isNull();
  }

  @Test
  @DisplayName("genera un UUID si no se recibe la cabecera")
  void given_sinCabecera_when_filtrar_then_generaUuid() throws Exception {
    MockHttpServletResponse respuesta = new MockHttpServletResponse();
    AtomicReference<String> enMdc = new AtomicReference<>();

    filtro.doFilter(new MockHttpServletRequest(), respuesta, cadenaQueCaptura(enMdc));

    String generado = respuesta.getHeader("X-Correlation-Id");
    assertThat(UUID.fromString(generado)).isNotNull();
    assertThat(enMdc.get()).isEqualTo(generado);
  }

  @Test
  @DisplayName("descarta valores inválidos (caracteres no permitidos o más de 100) y genera uno")
  void given_cabeceraInvalida_when_filtrar_then_generaUuid() throws Exception {
    for (String invalido : new String[] {"<script>", "x".repeat(101), "a b"}) {
      MockHttpServletRequest peticion = new MockHttpServletRequest();
      peticion.addHeader("X-Correlation-Id", invalido);
      MockHttpServletResponse respuesta = new MockHttpServletResponse();

      filtro.doFilter(peticion, respuesta, cadenaQueCaptura(new AtomicReference<>()));

      assertThat(respuesta.getHeader("X-Correlation-Id")).isNotEqualTo(invalido);
      assertThat(UUID.fromString(respuesta.getHeader("X-Correlation-Id"))).isNotNull();
    }
  }

  private static FilterChain cadenaQueCaptura(AtomicReference<String> destino) {
    return (req, res) -> destino.set(MDC.get("correlationId"));
  }
}
