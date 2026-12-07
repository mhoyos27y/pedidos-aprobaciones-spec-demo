package pe.pedidosaprobaciones.shared.infrastructure.security;

import java.util.EnumSet;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.exception.ReglaNegocioException;
import pe.pedidosaprobaciones.pedidos.domain.model.Actor;
import pe.pedidosaprobaciones.pedidos.domain.model.Rol;
import pe.pedidosaprobaciones.pedidos.domain.model.UsuarioId;

/**
 * Obtiene el {@link Actor} de la petición actual: {@code sub} del JWT y sus roles (research R4).
 */
@Component
public class ActorResolver {

  public Actor actual() {
    Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
    if (!(autenticacion instanceof JwtAuthenticationToken jwt)) {
      throw new ReglaNegocioException(
          CodigoError.NO_AUTENTICADO, "Se requiere un token JWT válido");
    }
    Set<Rol> roles = EnumSet.noneOf(Rol.class);
    for (GrantedAuthority autoridad : jwt.getAuthorities()) {
      String nombre = autoridad.getAuthority();
      if (nombre != null && nombre.startsWith(RolesClaimConverter.PREFIJO)) {
        roles.add(Rol.valueOf(nombre.substring(RolesClaimConverter.PREFIJO.length())));
      }
    }
    return new Actor(new UsuarioId(jwt.getToken().getSubject()), roles);
  }
}
