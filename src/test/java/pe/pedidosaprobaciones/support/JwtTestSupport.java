package pe.pedidosaprobaciones.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import pe.pedidosaprobaciones.pedidos.domain.model.Rol;
import pe.pedidosaprobaciones.shared.infrastructure.security.RolesClaimConverter;

/**
 * JWT de prueba con el mismo claim de roles que usa la aplicación (realm_access.roles), traducido a
 * autoridades por el mismo {@link RolesClaimConverter} de producción.
 */
public final class JwtTestSupport {

  public static final String CLAIM_ROLES = "realm_access.roles";

  private JwtTestSupport() {}

  /** Usuario autenticado con el id (claim {@code sub}) y los roles indicados. */
  public static JwtRequestPostProcessor usuario(String id, Rol... roles) {
    List<String> nombres = Arrays.stream(roles).map(Rol::name).toList();
    return jwt()
        .jwt(j -> j.subject(id).claim("realm_access", Map.of("roles", nombres)))
        .authorities(new RolesClaimConverter(CLAIM_ROLES));
  }

  public static JwtRequestPostProcessor solicitante(String id) {
    return usuario(id, Rol.SOLICITANTE);
  }

  public static JwtRequestPostProcessor aprobador(String id) {
    return usuario(id, Rol.APROBADOR);
  }

  public static JwtRequestPostProcessor auditor(String id) {
    return usuario(id, Rol.AUDITOR);
  }
}
