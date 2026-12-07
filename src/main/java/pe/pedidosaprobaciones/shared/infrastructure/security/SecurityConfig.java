package pe.pedidosaprobaciones.shared.infrastructure.security;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import pe.pedidosaprobaciones.pedidos.domain.model.Rol;
import tools.jackson.databind.json.JsonMapper;

/**
 * Seguridad de borde (Principio VI, research R4): OAuth2 Resource Server con JWT y reglas por
 * método y ruta. Los casos de uso vuelven a comprobar el rol (defensa en profundidad).
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

  private static final String PEDIDOS = "/api/v1/pedidos";
  private static final String PEDIDO = "/api/v1/pedidos/*";

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      JsonMapper jsonMapper,
      @Value("${app.security.roles-claim}") String claimRoles)
      throws Exception {
    JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
    conversor.setJwtGrantedAuthoritiesConverter(new RolesClaimConverter(claimRoles));

    http.csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth.requestMatchers("/actuator/health", "/actuator/health/**")
                .permitAll()
                .requestMatchers("/error")
                .permitAll()
                // Solicitante: registrar, modificar, enviar, anular y "mis pedidos".
                .requestMatchers(POST, PEDIDOS)
                .hasRole(Rol.SOLICITANTE.name())
                .requestMatchers(GET, PEDIDOS)
                .hasRole(Rol.SOLICITANTE.name())
                .requestMatchers(PUT, PEDIDO)
                .hasRole(Rol.SOLICITANTE.name())
                .requestMatchers(POST, PEDIDO + "/envio", PEDIDO + "/anulacion")
                .hasRole(Rol.SOLICITANTE.name())
                // Aprobador: decidir y consultar la bandeja.
                .requestMatchers(POST, PEDIDO + "/aprobacion", PEDIDO + "/rechazo")
                .hasRole(Rol.APROBADOR.name())
                .requestMatchers(GET, "/api/v1/bandeja")
                .hasRole(Rol.APROBADOR.name())
                // Detalle e historial: Solicitante, Aprobador o Auditor (FR-020, FR-021).
                .requestMatchers(GET, PEDIDO, PEDIDO + "/historial")
                .hasAnyRole(Rol.SOLICITANTE.name(), Rol.APROBADOR.name(), Rol.AUDITOR.name())
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(oauth2 ->
            oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(conversor))
                .authenticationEntryPoint(new ProblemDetailAuthenticationEntryPoint(jsonMapper))
                .accessDeniedHandler(new ProblemDetailAccessDeniedHandler(jsonMapper)))
        .exceptionHandling(e ->
            e.authenticationEntryPoint(new ProblemDetailAuthenticationEntryPoint(jsonMapper))
                .accessDeniedHandler(new ProblemDetailAccessDeniedHandler(jsonMapper)));
    return http.build();
  }
}
