package pe.pedidosaprobaciones.pedidos.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("UsuarioId y Actor: identidad de quien actúa")
class UsuarioIdTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  @DisplayName("UsuarioId no admite valor vacío")
  void given_valorVacio_when_crearUsuarioId_then_error(String valor) {
    assertThatThrownBy(() -> new UsuarioId(valor)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("dos UsuarioId con el mismo valor son iguales")
  void given_mismoValor_when_comparar_then_iguales() {
    assertThat(new UsuarioId("ana")).isEqualTo(new UsuarioId("ana"));
    assertThat(new UsuarioId("ana").valor()).isEqualTo("ana");
  }

  @Test
  @DisplayName("Actor conoce sus roles y su conjunto de roles es inmutable")
  void given_actorConRoles_when_consultar_then_tieneSoloEsosRoles() {
    Actor actor = new Actor(new UsuarioId("carla"), Set.of(Rol.SOLICITANTE, Rol.APROBADOR));

    assertThat(actor.tieneRol(Rol.APROBADOR)).isTrue();
    assertThat(actor.tieneRol(Rol.AUDITOR)).isFalse();
    assertThatThrownBy(() -> actor.roles().add(Rol.AUDITOR))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
