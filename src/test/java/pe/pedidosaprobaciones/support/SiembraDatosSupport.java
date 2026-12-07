package pe.pedidosaprobaciones.support;

import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Prepara datos de prueba con el usuario propietario de la base de datos (T013, hallazgo U5).
 *
 * <p>El usuario de la aplicación no puede escribir en {@code organigrama} ni modificar el
 * historial; las pruebas siembran sus datos por aquí y la aplicación bajo prueba sigue conectada
 * con su propio usuario.
 */
public final class SiembraDatosSupport {

  private final JdbcTemplate propietario;

  public SiembraDatosSupport(DataSource dataSourcePropietario) {
    this.propietario = new JdbcTemplate(dataSourcePropietario);
  }

  /** Ejecuta una sentencia con parámetros. */
  public int ejecutar(String sql, Object... parametros) {
    return propietario.update(sql, parametros);
  }

  /** Inserta por lotes (p. ej. los 10 000 pedidos de SC-008). */
  public void lote(String sql, List<Object[]> filas) {
    propietario.batchUpdate(sql, filas);
  }

  /** Acceso directo para consultas de verificación con privilegios de propietario. */
  public JdbcTemplate jdbc() {
    return propietario;
  }
}
