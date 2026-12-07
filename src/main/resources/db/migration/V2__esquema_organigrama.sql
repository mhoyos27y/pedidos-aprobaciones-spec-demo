-- Réplica de solo lectura del organigrama (research R3). La mantiene un proceso externo fuera de
-- alcance; Flyway solo define su estructura. La aplicación solo puede leerla.

CREATE TABLE organigrama.usuario (
    id          varchar(100)  PRIMARY KEY,
    nombre      varchar(200)  NOT NULL,
    superior_id varchar(100)  REFERENCES organigrama.usuario (id)
);

CREATE INDEX ix_usuario_superior ON organigrama.usuario (superior_id);

CREATE TABLE organigrama.usuario_rol_aprobacion (
    usuario_id varchar(100)  NOT NULL REFERENCES organigrama.usuario (id),
    rol        varchar(10)   NOT NULL,
    PRIMARY KEY (usuario_id, rol),
    CONSTRAINT ck_usuario_rol CHECK (rol IN ('JEFE', 'GERENTE'))
);

GRANT USAGE ON SCHEMA organigrama TO ${app_user};
GRANT SELECT ON organigrama.usuario, organigrama.usuario_rol_aprobacion TO ${app_user};
