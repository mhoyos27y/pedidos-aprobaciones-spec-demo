package pe.pedidosaprobaciones.pedidos.domain.model;

/**
 * Identificador de un usuario: el {@code sub} del token, igual al id de la réplica del organigrama.
 */
public record UsuarioId(String valor) {

  public UsuarioId {
    if (valor == null || valor.isBlank()) {
      throw new IllegalArgumentException("El id de usuario no puede estar vacío");
    }
  }

  @Override
  public String toString() {
    return valor;
  }
}
