package pe.pedidosaprobaciones.pedidos.domain.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ReglaNegocioException: violación de regla con código estable")
class ReglaNegocioExceptionTest {

  @Test
  @DisplayName("conserva el código y el detalle")
  void given_codigoYDetalle_when_crear_then_losConserva() {
    ReglaNegocioException e =
        new ReglaNegocioException(CodigoError.PEDIDO_NO_EDITABLE, "solo en BORRADOR");

    assertThat(e.codigo()).isEqualTo(CodigoError.PEDIDO_NO_EDITABLE);
    assertThat(e).hasMessage("solo en BORRADOR");
  }

  @Test
  @DisplayName("el código es obligatorio")
  void given_sinCodigo_when_crear_then_error() {
    assertThatThrownBy(() -> new ReglaNegocioException(null, "x"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
