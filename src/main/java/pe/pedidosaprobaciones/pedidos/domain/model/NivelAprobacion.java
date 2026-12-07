package pe.pedidosaprobaciones.pedidos.domain.model;

/** Niveles de aprobación, en orden (RN-05, RN-07). */
public enum NivelAprobacion {
  JEFE(1),
  GERENTE(2);

  private final int orden;

  NivelAprobacion(int orden) {
    this.orden = orden;
  }

  public int orden() {
    return orden;
  }
}
