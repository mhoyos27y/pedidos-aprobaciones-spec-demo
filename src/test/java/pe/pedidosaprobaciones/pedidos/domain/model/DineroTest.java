package pe.pedidosaprobaciones.pedidos.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Dinero: montos exactos en soles (Constitución V, RN-03)")
class DineroTest {

  @Test
  @DisplayName("se expresa en soles (PEN) con escala 2")
  void given_montoConUnDecimal_when_crearSoles_then_escalaDosYMonedaPen() {
    Dinero dinero = Dinero.soles(new BigDecimal("10.5"));

    assertThat(dinero.monto()).isEqualTo(new BigDecimal("10.50"));
    assertThat(dinero.monto().scale()).isEqualTo(2);
    assertThat(dinero.moneda()).isEqualTo(Moneda.PEN);
  }

  @Test
  @DisplayName("los ceros finales no cuentan: 10.500 equivale a 10.50")
  void given_cerosFinales_when_crearSoles_then_seNormaliza() {
    assertThat(Dinero.soles("10.500")).isEqualTo(Dinero.soles("10.50"));
  }

  @Test
  @DisplayName("nunca redondea: más de 2 decimales significativos se rechaza")
  void given_tresDecimalesSignificativos_when_crearSoles_then_error() {
    assertThatThrownBy(() -> Dinero.soles("10.555")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("no admite montos nulos ni negativos")
  void given_montoNuloONegativo_when_crear_then_error() {
    assertThatThrownBy(() -> Dinero.soles((BigDecimal) null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Dinero.soles("-0.01")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Dinero(BigDecimal.ONE, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("la suma es exacta (0.10 + 0.20 = 0.30)")
  void given_dosMontos_when_sumar_then_resultadoExacto() {
    assertThat(Dinero.soles("0.10").sumar(Dinero.soles("0.20"))).isEqualTo(Dinero.soles("0.30"));
  }

  @Test
  @DisplayName("multiplicar por una cantidad entera es exacto")
  void given_montoYCantidad_when_multiplicar_then_resultadoExacto() {
    assertThat(Dinero.soles("2000.00").multiplicar(4)).isEqualTo(Dinero.soles("8000.00"));
    assertThat(Dinero.soles("0.01").multiplicar(9999)).isEqualTo(Dinero.soles("99.99"));
  }

  @Test
  @DisplayName("compara montos: 5 000.01 es mayor que 5 000.00")
  void given_dosMontos_when_comparar_then_ordenCorrecto() {
    assertThat(Dinero.soles("5000.01").esMayorQue(Dinero.soles("5000.00"))).isTrue();
    assertThat(Dinero.soles("5000.00").esMayorQue(Dinero.soles("5000.00"))).isFalse();
    assertThat(Dinero.cero()).isEqualTo(Dinero.soles("0"));
  }
}
