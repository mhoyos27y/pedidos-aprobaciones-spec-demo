package pe.pedidosaprobaciones.pedidos.domain.exception;

/**
 * Violación de una regla con su código estable. Es la única excepción de reglas del dominio; el
 * borde la traduce a Problem Details (research R6). Es {@code final}: no admite subtipos.
 */
public final class ReglaNegocioException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final CodigoError codigo;

  public ReglaNegocioException(CodigoError codigo, String detalle) {
    super(detalle);
    if (codigo == null) {
      throw new IllegalArgumentException("El código de error es obligatorio");
    }
    this.codigo = codigo;
  }

  public CodigoError codigo() {
    return codigo;
  }
}
