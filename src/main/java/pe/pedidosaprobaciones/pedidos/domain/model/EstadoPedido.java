package pe.pedidosaprobaciones.pedidos.domain.model;

/** Estados del ciclo de vida del pedido (Constitución V; spec, Transiciones de estado). */
public enum EstadoPedido {
  BORRADOR,
  ENVIADO,
  EN_APROBACION,
  APROBADO,
  RECHAZADO,
  CANCELADO;

  /** APROBADO, RECHAZADO y CANCELADO no admiten más acciones (RN-08). */
  public boolean esFinal() {
    return this == APROBADO || this == RECHAZADO || this == CANCELADO;
  }
}
