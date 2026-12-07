package pe.pedidosaprobaciones.shared.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.exception.ReglaNegocioException;

@DisplayName("IfMatchSupport: ETag fuerte \"{version}\" e If-Match (research R8, hallazgo A3)")
class IfMatchSupportTest {

  @Test
  @DisplayName("el ETag de la versión 3 es \"3\", con comillas")
  void given_version3_when_generarEtag_then_entreComillas() {
    assertThat(IfMatchSupport.etag(3)).isEqualTo("\"3\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {"\"3\"", "3", " \"3\" "})
  @DisplayName("If-Match con o sin comillas se acepta como versión 3")
  void given_ifMatchValido_when_leer_then_version3(String ifMatch) {
    assertThat(IfMatchSupport.version(ifMatch)).isEqualTo(3L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"W/\"3\"", "*", "abc", "\"3", "-1", "3.5"})
  @DisplayName("ETag débil, comodín o valor no numérico → SOLICITUD_INVALIDA")
  void given_ifMatchInvalido_when_leer_then_solicitudInvalida(String ifMatch) {
    assertThatThrownBy(() -> IfMatchSupport.version(ifMatch))
        .isInstanceOfSatisfying(
            ReglaNegocioException.class,
            e -> assertThat(e.codigo()).isEqualTo(CodigoError.SOLICITUD_INVALIDA));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @DisplayName("sin If-Match → PRECONDICION_REQUERIDA")
  void given_sinIfMatch_when_leer_then_precondicionRequerida(String ifMatch) {
    assertThatThrownBy(() -> IfMatchSupport.version(ifMatch))
        .isInstanceOfSatisfying(
            ReglaNegocioException.class,
            e -> assertThat(e.codigo()).isEqualTo(CodigoError.PRECONDICION_REQUERIDA));
  }
}
