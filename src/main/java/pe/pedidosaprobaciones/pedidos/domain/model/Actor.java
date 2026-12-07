package pe.pedidosaprobaciones.pedidos.domain.model;

import java.util.EnumSet;
import java.util.Set;

/** Quién ejecuta una operación y con qué roles (research R4). */
public record Actor(UsuarioId id, Set<Rol> roles) {

  public Actor {
    if (id == null) {
      throw new IllegalArgumentException("El actor debe tener id");
    }
    roles = roles == null || roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
  }

  public boolean tieneRol(Rol rol) {
    return roles.contains(rol);
  }
}
