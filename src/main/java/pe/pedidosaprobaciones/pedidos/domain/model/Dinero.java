package pe.pedidosaprobaciones.pedidos.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Monto exacto con moneda explícita (Constitución V). Escala 2, nunca negativo y nunca redondea: un
 * valor con más de 2 decimales significativos se rechaza (RN-12, research R11).
 */
public record Dinero(BigDecimal monto, Moneda moneda) {

  private static final int ESCALA = 2;

  public Dinero {
    if (monto == null || moneda == null) {
      throw new IllegalArgumentException("El monto y la moneda son obligatorios");
    }
    if (monto.signum() < 0) {
      throw new IllegalArgumentException("El monto no puede ser negativo");
    }
    try {
      monto = monto.setScale(ESCALA, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException e) {
      throw new IllegalArgumentException("El monto tiene más de 2 decimales significativos", e);
    }
  }

  public static Dinero soles(BigDecimal monto) {
    return new Dinero(monto, Moneda.PEN);
  }

  public static Dinero soles(String monto) {
    return soles(new BigDecimal(monto));
  }

  public static Dinero cero() {
    return soles(BigDecimal.ZERO);
  }

  public Dinero sumar(Dinero otro) {
    exigirMismaMoneda(otro);
    return new Dinero(monto.add(otro.monto), moneda);
  }

  public Dinero multiplicar(int cantidad) {
    return new Dinero(monto.multiply(BigDecimal.valueOf(cantidad)), moneda);
  }

  public boolean esMayorQue(Dinero otro) {
    exigirMismaMoneda(otro);
    return monto.compareTo(otro.monto) > 0;
  }

  private void exigirMismaMoneda(Dinero otro) {
    if (otro.moneda != moneda) {
      throw new IllegalArgumentException("No se pueden operar montos en monedas distintas");
    }
  }
}
