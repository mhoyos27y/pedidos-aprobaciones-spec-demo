package pe.pedidosaprobaciones.pedidos.domain.model;

/**
 * Roles de autorización de la constitución (Principio VI, v1.1.0). Jefe y Gerente son niveles de
 * aprobación ({@link NivelAprobacion}) de un usuario con rol {@code APROBADOR}.
 */
public enum Rol {
  SOLICITANTE,
  APROBADOR,
  AUDITOR,
  /** Sin facultades en la feature 001. */
  ADMINISTRADOR
}
