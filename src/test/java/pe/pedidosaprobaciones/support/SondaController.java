package pe.pedidosaprobaciones.support;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.exception.ReglaNegocioException;

/**
 * Controlador de pruebas (solo en src/test) para ejercitar la traducción de errores, la seguridad
 * de borde y los logs sin depender de las historias de usuario.
 */
@RestController
@RequestMapping("/api/v1/_sonda")
public class SondaController {

  /** Cuerpo con la misma forma que las líneas del contrato. */
  public record SondaLineas(List<SondaLinea> lineas) {}

  /** Línea con los tipos del contrato (cantidad entera, precio decimal). */
  public record SondaLinea(String descripcion, Integer cantidad, BigDecimal precioUnitario) {}

  /** Cuerpo con textos de decisión (motivo y comentario). */
  public record SondaTextos(String motivo, String comentario) {}

  @GetMapping("/errores/{codigo}")
  public void error(@PathVariable String codigo) {
    throw new ReglaNegocioException(CodigoError.valueOf(codigo), "detalle de prueba");
  }

  @PostMapping("/lineas")
  public SondaLineas lineas(@RequestBody SondaLineas cuerpo) {
    return cuerpo;
  }

  @GetMapping("/concurrencia")
  public void concurrencia() {
    throw new OptimisticLockingFailureException("versión desactualizada");
  }

  @GetMapping("/if-match")
  public String ifMatch(@RequestHeader("If-Match") String ifMatch) {
    return ifMatch;
  }

  @GetMapping("/idempotencia")
  public String idempotencia(@RequestHeader("Idempotency-Key") String clave) {
    return clave;
  }

  @PostMapping("/textos")
  public void textos(@RequestBody SondaTextos cuerpo) {
    throw new ReglaNegocioException(
        CodigoError.TEXTO_LONGITUD_INVALIDA, "El motivo debe tener entre 10 y 500 caracteres");
  }

  @GetMapping("/inesperado")
  public void inesperado() {
    throw new IllegalStateException("fallo interno con datos internos");
  }
}
