package pe.pedidosaprobaciones.shared.infrastructure.security;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import pe.pedidosaprobaciones.pedidos.domain.model.Rol;

/**
 * Traduce el claim de roles del JWT (configurable; anidado con puntos, p. ej. {@code
 * realm_access.roles}) a autoridades {@code ROLE_*}. Ignora los roles que no son de la constitución
 * (research R4).
 */
public class RolesClaimConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

  public static final String PREFIJO = "ROLE_";

  private static final Set<String> ROLES_CONOCIDOS =
      Arrays.stream(Rol.values()).map(Rol::name).collect(Collectors.toUnmodifiableSet());

  private final List<String> rutaClaim;

  public RolesClaimConverter(String claim) {
    this.rutaClaim = List.of(claim.split("\\."));
  }

  @Override
  public Collection<GrantedAuthority> convert(Jwt jwt) {
    Object valor = jwt.getClaims();
    for (String parte : rutaClaim) {
      if (!(valor instanceof Map<?, ?> mapa)) {
        return List.of();
      }
      valor = mapa.get(parte);
    }
    if (!(valor instanceof Collection<?> roles)) {
      return List.of();
    }
    return roles.stream()
        .map(String::valueOf)
        .filter(ROLES_CONOCIDOS::contains)
        .distinct()
        .<GrantedAuthority>map(rol -> new SimpleGrantedAuthority(PREFIJO + rol))
        .toList();
  }
}
