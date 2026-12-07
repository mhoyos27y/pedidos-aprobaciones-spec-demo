package pe.pedidosaprobaciones.pedidos.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Estados y niveles del pedido (RN-05, RN-08)")
class EnumeracionesDominioTest {

  @ParameterizedTest
  @EnumSource(
      value = EstadoPedido.class,
      names = {"APROBADO", "RECHAZADO", "CANCELADO"})
  @DisplayName("RN-08: APROBADO, RECHAZADO y CANCELADO son estados finales")
  void given_estadoFinal_when_consultar_then_esFinal(EstadoPedido estado) {
    assertThat(estado.esFinal()).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = EstadoPedido.class,
      names = {"BORRADOR", "ENVIADO", "EN_APROBACION"})
  @DisplayName("BORRADOR, ENVIADO y EN_APROBACION no son finales")
  void given_estadoNoFinal_when_consultar_then_noEsFinal(EstadoPedido estado) {
    assertThat(estado.esFinal()).isFalse();
  }

  @Test
  @DisplayName("el nivel Jefe va antes que el nivel Gerente")
  void given_niveles_when_consultarOrden_then_jefePrimero() {
    assertThat(NivelAprobacion.JEFE.orden()).isEqualTo(1);
    assertThat(NivelAprobacion.GERENTE.orden()).isEqualTo(2);
  }

  @Test
  @DisplayName("UsuarioId se muestra con su valor")
  void given_usuarioId_when_toString_then_valor() {
    assertThat(new UsuarioId("ana")).hasToString("ana");
  }

  @Test
  @DisplayName("un Actor necesita id")
  void given_actorSinId_when_crear_then_error() {
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> new Actor(null, java.util.Set.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("un Actor sin roles tiene un conjunto vacío, no nulo")
  void given_actorSinRoles_when_crear_then_rolesVacios() {
    assertThat(new Actor(new UsuarioId("x"), null).roles()).isEmpty();
  }
}
