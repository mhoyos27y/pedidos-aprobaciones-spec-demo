-- Usuario de la aplicación para las pruebas (research R3/R12, tarea T013).
-- Flyway migra con el usuario propietario del contenedor; la aplicación usa este usuario.
CREATE ROLE pedidos_app LOGIN PASSWORD 'pedidos_app';
