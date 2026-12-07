-- Organigrama de ejemplo, solo perfil local (T021). Mismos ids que docker/keycloak/realm-pedidos.json.
-- Repetible: se vuelve a aplicar si cambia. Organigrama:
--   marta (GERENTE, cima) <- luis (JEFE) <- ana, carla (JEFE)
--   sofia (auditora) y pedro (sin Jefe en su línea) sin superior.

INSERT INTO organigrama.usuario (id, nombre, superior_id) VALUES
    ('11111111-0000-4000-8000-000000000004', 'Marta Gerente', NULL),
    ('11111111-0000-4000-8000-000000000002', 'Luis Jefe', '11111111-0000-4000-8000-000000000004'),
    ('11111111-0000-4000-8000-000000000001', 'Ana Solicitante', '11111111-0000-4000-8000-000000000002'),
    ('11111111-0000-4000-8000-000000000003', 'Carla Jefa', '11111111-0000-4000-8000-000000000002'),
    ('11111111-0000-4000-8000-000000000005', 'Sofia Auditora', NULL),
    ('11111111-0000-4000-8000-000000000006', 'Pedro Solicitante', NULL)
ON CONFLICT (id) DO UPDATE SET nombre = EXCLUDED.nombre, superior_id = EXCLUDED.superior_id;

DELETE FROM organigrama.usuario_rol_aprobacion WHERE usuario_id IN ('11111111-0000-4000-8000-000000000004', '11111111-0000-4000-8000-000000000002', '11111111-0000-4000-8000-000000000001', '11111111-0000-4000-8000-000000000003', '11111111-0000-4000-8000-000000000005', '11111111-0000-4000-8000-000000000006');

INSERT INTO organigrama.usuario_rol_aprobacion (usuario_id, rol) VALUES
    ('11111111-0000-4000-8000-000000000002', 'JEFE'),
    ('11111111-0000-4000-8000-000000000003', 'JEFE'),
    ('11111111-0000-4000-8000-000000000004', 'GERENTE');
