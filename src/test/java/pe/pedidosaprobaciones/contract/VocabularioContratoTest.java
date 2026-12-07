package pe.pedidosaprobaciones.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.model.AccionPedido;
import pe.pedidosaprobaciones.pedidos.domain.model.Decision;
import pe.pedidosaprobaciones.pedidos.domain.model.EstadoPedido;
import pe.pedidosaprobaciones.pedidos.domain.model.NivelAprobacion;

/**
 * El lenguaje ubicuo del dominio coincide con el del contrato (Principios I y VIII): los enums del
 * dominio tienen exactamente los valores, y en el mismo orden, que los del OpenAPI.
 */
@DisplayName("Vocabulario: enums del dominio = enums del contrato OpenAPI")
class VocabularioContratoTest {

  private static Map<String, Object> esquemas;

  @BeforeAll
  @SuppressWarnings("unchecked")
  static void cargarContrato() throws IOException {
    try (InputStream contrato = Files.newInputStream(Path.of(OpenApiContractSupport.CONTRATO))) {
      Map<String, Object> raiz = new Yaml().load(contrato);
      esquemas =
          (Map<String, Object>) ((Map<String, Object>) raiz.get("components")).get("schemas");
    }
  }

  @Test
  @DisplayName("EstadoPedido")
  void given_contrato_when_compararEstados_then_iguales() {
    assertThat(nombres(EstadoPedido.values())).isEqualTo(enumDelContrato("EstadoPedido"));
  }

  @Test
  @DisplayName("NivelAprobacion")
  void given_contrato_when_compararNiveles_then_iguales() {
    assertThat(nombres(NivelAprobacion.values())).isEqualTo(enumDelContrato("NivelAprobacion"));
  }

  @Test
  @DisplayName("AccionPedido")
  void given_contrato_when_compararAcciones_then_iguales() {
    assertThat(nombres(AccionPedido.values())).isEqualTo(enumDelContrato("AccionPedido"));
  }

  @Test
  @DisplayName("Decision")
  void given_contrato_when_compararDecisiones_then_iguales() {
    assertThat(nombres(Decision.values())).isEqualTo(enumDelContrato("Decision"));
  }

  @Test
  @DisplayName("CodigoError")
  void given_contrato_when_compararCodigos_then_iguales() {
    assertThat(nombres(CodigoError.values())).isEqualTo(enumDelContrato("CodigoError"));
  }

  @SuppressWarnings("unchecked")
  private static List<String> enumDelContrato(String esquema) {
    return (List<String>) ((Map<String, Object>) esquemas.get(esquema)).get("enum");
  }

  private static List<String> nombres(Enum<?>[] valores) {
    return Arrays.stream(valores).map(Enum::name).toList();
  }
}
