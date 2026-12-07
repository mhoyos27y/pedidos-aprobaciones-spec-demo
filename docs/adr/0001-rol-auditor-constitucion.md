# ADR 0001: Incorporar el rol AUDITOR a la constitución (v1.1.0)

- **Estado**: Propuesto (pendiente de aprobación del equipo en el PR)
- **Fecha**: 2026-12-06
- **Tipo de enmienda**: MENOR (1.0.0 → 1.1.0)
- **Principio afectado**: VI. Seguridad

## Contexto

La constitución v1.0.0 define tres roles de autorización: `SOLICITANTE`, `APROBADOR` y
`ADMINISTRADOR`. La spec `specs/001-registro-aprobacion-pedidos/spec.md` (historia US6, FR-016 y
FR-020) requiere un Auditor que consulte cualquier pedido y su historial completo sin poder
ejecutar acciones. En la sesión de clarificación del 2026-11-17 se decidió que el Auditor es un
rol propio de solo consulta, y la spec lo declaró como dependencia previa al plan.

## Decisión

Se amplía el Principio VI:

- `AUDITOR` se agrega a los roles de autorización, aplicados en el borde y en los casos de uso.
- `AUDITOR` es de solo consulta: puede leer cualquier pedido y su auditoría completa y no puede
  crear, modificar ni eliminar datos ni cambiar el estado de un pedido.
- Sus facultades de consulta no se otorgan implícitamente a otros roles.
- Nuevo criterio verificable: pruebas de integración y de caso de uso demuestran que `AUDITOR`
  recibe 403 en toda operación de escritura y puede consultar pedidos y su auditoría.

## Alternativas consideradas

- **Facultad de solo consulta del `ADMINISTRADOR`** (plan B de la spec): descartada porque mezcla
  administración y control, y obliga a dar permisos administrativos a quien solo debe auditar,
  en contra de la segregación de funciones.
- **Sin rol de auditoría** (consulta por base de datos o reportes externos): descartada porque
  incumple SC-007 (reconstruir la historia de un pedido en una sola consulta) y deja el acceso
  fuera de la autorización del sistema.

## Consecuencias

- La spec 001 puede pasar a `/speckit-plan` sin la dependencia pendiente; su sección
  Assumptions → Roles debe actualizarse para reflejar la enmienda y retirar el plan B.
- El plan y las tareas deben incluir las pruebas de autorización del rol `AUDITOR`.
- El proveedor de identidad (OAuth2/OIDC) debe emitir el rol `AUDITOR` en el token.
