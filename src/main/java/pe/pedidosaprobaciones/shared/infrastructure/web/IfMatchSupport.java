package pe.pedidosaprobaciones.shared.infrastructure.web;

import java.util.regex.Pattern;
import pe.pedidosaprobaciones.pedidos.domain.exception.CodigoError;
import pe.pedidosaprobaciones.pedidos.domain.exception.ReglaNegocioException;

/**
 * ETag fuerte {@code "{version}"} e interpretación de {@code If-Match} (research R8, hallazgo A3).
 * El campo {@code version} de las respuestas lleva exactamente la misma cadena que el ETag.
 */
public final class IfMatchSupport {

  private static final Pattern NUMERO = Pattern.compile("^\\d{1,18}$");

  private IfMatchSupport() {}

  /** ETag fuerte, con comillas: la versión 3 produce {@code "3"}. */
  public static String etag(long version) {
    return "\"" + version + "\"";
  }

  /**
   * Versión indicada en {@code If-Match}. Acepta el valor con o sin comillas; rechaza ETag débil,
   * comodín y valores no numéricos.
   */
  public static long version(String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      throw new ReglaNegocioException(
          CodigoError.PRECONDICION_REQUERIDA,
          "Falta la cabecera If-Match con la versión del pedido");
    }
    String valor = ifMatch.strip();
    if (valor.length() >= 2 && valor.startsWith("\"") && valor.endsWith("\"")) {
      valor = valor.substring(1, valor.length() - 1);
    }
    if (!NUMERO.matcher(valor).matches()) {
      throw new ReglaNegocioException(
          CodigoError.SOLICITUD_INVALIDA,
          "If-Match debe contener la versión del pedido, por ejemplo \"3\"");
    }
    return Long.parseLong(valor);
  }
}
