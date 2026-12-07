package pe.pedidosaprobaciones.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL 16 real para las pruebas de integración (Principio II: sin H2).
 *
 * <p>Usa dos usuarios de base de datos (T013, T015): Flyway migra con el usuario propietario del
 * contenedor y la aplicación se conecta con {@code pedidos_app}, que solo tiene los permisos que le
 * dan las migraciones.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfig {

  public static final String USUARIO_APP = "pedidos_app";

  @Bean
  PostgreSQLContainer postgres() {
    return new PostgreSQLContainer("postgres:16.16-alpine")
        .withInitScript("testcontainers/init-usuarios.sql");
  }

  @Bean
  DynamicPropertyRegistrar propiedadesBaseDeDatos(PostgreSQLContainer postgres) {
    return registro -> {
      registro.add("spring.datasource.url", postgres::getJdbcUrl);
      registro.add("spring.datasource.username", () -> USUARIO_APP);
      registro.add("spring.datasource.password", () -> USUARIO_APP);
      registro.add("spring.flyway.user", postgres::getUsername);
      registro.add("spring.flyway.password", postgres::getPassword);
    };
  }

  @Bean
  SiembraDatosSupport siembraDatosSupport(PostgreSQLContainer postgres) {
    return new SiembraDatosSupport(
        new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
  }
}
