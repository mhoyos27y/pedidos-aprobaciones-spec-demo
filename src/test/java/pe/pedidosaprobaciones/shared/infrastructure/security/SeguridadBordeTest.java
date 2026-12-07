package pe.pedidosaprobaciones.shared.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static pe.pedidosaprobaciones.support.JwtTestSupport.aprobador;
import static pe.pedidosaprobaciones.support.JwtTestSupport.auditor;
import static pe.pedidosaprobaciones.support.JwtTestSupport.solicitante;
import static pe.pedidosaprobaciones.support.JwtTestSupport.usuario;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import pe.pedidosaprobaciones.pedidos.domain.model.Actor;
import pe.pedidosaprobaciones.pedidos.domain.model.Rol;
import pe.pedidosaprobaciones.pedidos.domain.model.UsuarioId;
import pe.pedidosaprobaciones.support.PruebaIntegracion;

@DisplayName("Seguridad de borde: JWT, roles y Problem Details (Principio VI, research R4)")
class SeguridadBordeTest {

  @Nested
  @PruebaIntegracion
  @ExtendWith(OutputCaptureExtension.class)
  @DisplayName("con la aplicación completa")
  class ConAplicacion {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("sin token → 401 NO_AUTENTICADO con Problem Details y correlationId")
    void given_sinToken_when_consultarBandeja_then_401() throws Exception {
      mockMvc
          .perform(get("/api/v1/bandeja"))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
          .andExpect(jsonPath("$.status").value(401))
          .andExpect(jsonPath("$.correlationId").isNotEmpty())
          .andExpect(header().exists("X-Correlation-Id"));
    }

    @Test
    @DisplayName("un Auditor que intenta registrar un pedido → 403 ROL_NO_AUTORIZADO")
    void given_auditor_when_registrarPedido_then_403() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/pedidos")
                  .with(auditor("sofia"))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{}"))
          .andExpect(status().isForbidden())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.codigo").value("ROL_NO_AUTORIZADO"));
    }

    @Test
    @DisplayName("un Solicitante que consulta la bandeja → 403 ROL_NO_AUTORIZADO")
    void given_solicitante_when_consultarBandeja_then_403() throws Exception {
      mockMvc
          .perform(get("/api/v1/bandeja").with(solicitante("ana")))
          .andExpect(status().isForbidden())
          .andExpect(jsonPath("$.codigo").value("ROL_NO_AUTORIZADO"));
    }

    @Test
    @DisplayName("un usuario con solo ADMINISTRADOR no pasa ninguna regla de la feature")
    void given_administrador_when_consultarDetalle_then_403() throws Exception {
      mockMvc
          .perform(get("/api/v1/pedidos/PED-2026-000001").with(usuario("admin", Rol.ADMINISTRADOR)))
          .andExpect(status().isForbidden())
          .andExpect(jsonPath("$.codigo").value("ROL_NO_AUTORIZADO"));
    }

    @Test
    @DisplayName("con el rol correcto la seguridad deja pasar (la ruta aún no existe: 404)")
    void given_rolCorrecto_when_llamar_then_pasaLaSeguridad() throws Exception {
      mockMvc
          .perform(get("/api/v1/bandeja").with(aprobador("luis")))
          .andExpect(status().isNotFound());
      mockMvc
          .perform(get("/api/v1/pedidos/PED-2026-000001/historial").with(auditor("sofia")))
          .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("las probes de Actuator son públicas y responden UP")
    void given_sinToken_when_consultarProbes_then_up() throws Exception {
      mockMvc
          .perform(get("/actuator/health/liveness"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("UP"));
      mockMvc
          .perform(get("/actuator/health/readiness"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName(
        "los logs no contienen el token, la cabecera Authorization, motivos ni comentarios")
    void given_peticionesConDatosSensibles_when_procesar_then_noAparecenEnLogs(
        CapturedOutput salida) throws Exception {
      String token = "eyJhbGciOiJSUzI1NiJ9.token-secreto-de-prueba.firma";
      mockMvc
          .perform(get("/api/v1/bandeja").header("Authorization", "Bearer " + token))
          .andExpect(status().isUnauthorized());
      mockMvc
          .perform(
              post("/api/v1/_sonda/textos")
                  .with(solicitante("ana"))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      "{\"motivo\":\"motivo-confidencial-123\","
                          + "\"comentario\":\"comentario-confidencial-456\"}"))
          .andExpect(status().isBadRequest());
      mockMvc
          .perform(get("/api/v1/_sonda/inesperado").with(solicitante("ana")))
          .andExpect(status().isInternalServerError());

      assertThat(salida.getAll())
          .doesNotContain(token)
          .doesNotContain("Bearer ")
          .doesNotContain("motivo-confidencial-123")
          .doesNotContain("comentario-confidencial-456");
    }
  }

  @Nested
  @DisplayName("RolesClaimConverter y ActorResolver")
  class Conversion {

    @AfterEach
    void limpiar() {
      SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("lee roles del claim anidado realm_access.roles e ignora los desconocidos")
    void given_claimAnidado_when_convertir_then_soloRolesConocidos() {
      Jwt jwt =
          jwtCon(
              Map.of(
                  "realm_access",
                  Map.of("roles", List.of("SOLICITANTE", "APROBADOR", "offline_access"))));

      assertThat(nombres(new RolesClaimConverter("realm_access.roles").convert(jwt)))
          .containsExactlyInAnyOrder("ROLE_SOLICITANTE", "ROLE_APROBADOR");
    }

    @Test
    @DisplayName("lee roles de un claim plano configurable")
    void given_claimPlano_when_convertir_then_roles() {
      Jwt jwt = jwtCon(Map.of("roles", List.of("AUDITOR")));

      assertThat(nombres(new RolesClaimConverter("roles").convert(jwt)))
          .containsExactly("ROLE_AUDITOR");
    }

    @Test
    @DisplayName("sin el claim de roles no hay autoridades")
    void given_sinClaim_when_convertir_then_vacio() {
      assertThat(new RolesClaimConverter("realm_access.roles").convert(jwtCon(Map.of()))).isEmpty();
    }

    @Test
    @DisplayName("ActorResolver construye el Actor con el sub del token y sus roles")
    void given_autenticacionJwt_when_resolver_then_actor() {
      Jwt jwt =
          jwtCon(Map.of("realm_access", Map.of("roles", List.of("SOLICITANTE", "APROBADOR"))));
      SecurityContextHolder.getContext()
          .setAuthentication(
              new JwtAuthenticationToken(
                  jwt, new RolesClaimConverter("realm_access.roles").convert(jwt)));

      Actor actor = new ActorResolver().actual();

      assertThat(actor.id()).isEqualTo(new UsuarioId("carla"));
      assertThat(actor.roles()).containsExactlyInAnyOrder(Rol.SOLICITANTE, Rol.APROBADOR);
    }

    private static Jwt jwtCon(Map<String, Object> claims) {
      Jwt.Builder builder =
          Jwt.withTokenValue("t")
              .header("alg", "none")
              .subject("carla")
              .issuedAt(Instant.now())
              .expiresAt(Instant.now().plusSeconds(60));
      claims.forEach(builder::claim);
      return builder.build();
    }

    private static List<String> nombres(java.util.Collection<GrantedAuthority> autoridades) {
      return autoridades.stream().map(GrantedAuthority::getAuthority).toList();
    }
  }
}
