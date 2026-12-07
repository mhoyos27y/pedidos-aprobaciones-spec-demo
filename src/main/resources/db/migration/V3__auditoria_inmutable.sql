-- Historial inmutable (FR-017, FR-018, RN-14, research R12): solo inserción.

CREATE TABLE pedidos.registro_auditoria (
    id             bigint        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id      uuid          NOT NULL REFERENCES pedidos.pedido (id),
    accion         varchar(20)   NOT NULL,
    actor_id       varchar(100)  NOT NULL,
    instante       timestamptz   NOT NULL,
    estado_origen  varchar(20),
    estado_destino varchar(20)   NOT NULL,
    texto          varchar(500),
    detalle        jsonb,
    CONSTRAINT ck_auditoria_accion CHECK (accion IN
        ('REGISTRAR', 'MODIFICAR', 'ENVIAR', 'DETERMINAR_RUTA', 'APROBAR', 'RECHAZAR', 'ANULAR'))
);

CREATE INDEX ix_registro_auditoria_pedido ON pedidos.registro_auditoria (pedido_id, instante, id);

-- Primera barrera: el usuario de la aplicación solo puede leer e insertar.
GRANT SELECT, INSERT ON pedidos.registro_auditoria TO ${app_user};
REVOKE UPDATE, DELETE, TRUNCATE ON pedidos.registro_auditoria FROM ${app_user};

-- Segunda barrera: ningún usuario puede modificar ni borrar filas.
CREATE FUNCTION pedidos.impedir_modificacion_auditoria() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'pedidos.registro_auditoria es inmutable (RN-14): % no permitido', TG_OP;
END;
$$;

CREATE TRIGGER tr_registro_auditoria_inmutable
    BEFORE UPDATE OR DELETE ON pedidos.registro_auditoria
    FOR EACH ROW EXECUTE FUNCTION pedidos.impedir_modificacion_auditoria();
