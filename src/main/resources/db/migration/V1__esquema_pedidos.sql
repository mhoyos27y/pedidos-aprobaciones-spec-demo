-- Esquema del módulo pedidos (data-model.md §4). El esquema lo crea Flyway (spring.flyway.schemas).

CREATE SEQUENCE pedidos.numero_pedido_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE pedidos.pedido (
    id                     uuid           PRIMARY KEY,
    numero                 varchar(20)    NOT NULL,
    creador_id             varchar(100)   NOT NULL,
    estado                 varchar(20)    NOT NULL,
    monto_total            numeric(9, 2)  NOT NULL,
    moneda                 char(3)        NOT NULL DEFAULT 'PEN',
    nivel_pendiente        varchar(10),
    aprobador_pendiente_id varchar(100),
    fecha_registro         timestamptz    NOT NULL,
    fecha_envio            timestamptz,
    fecha_ultima_accion    timestamptz    NOT NULL,
    version                bigint         NOT NULL DEFAULT 0,
    CONSTRAINT uq_pedido_numero UNIQUE (numero),
    CONSTRAINT ck_pedido_estado CHECK (estado IN
        ('BORRADOR', 'ENVIADO', 'EN_APROBACION', 'APROBADO', 'RECHAZADO', 'CANCELADO')),
    CONSTRAINT ck_pedido_monto CHECK (monto_total >= 0 AND monto_total <= 50000.00),
    CONSTRAINT ck_pedido_moneda CHECK (moneda = 'PEN'),
    CONSTRAINT ck_pedido_nivel CHECK (nivel_pendiente IN ('JEFE', 'GERENTE'))
);

-- Bandeja (R13): pedidos EN_APROBACION del aprobador pendiente, por fecha de envío ascendente.
CREATE INDEX ix_pedido_bandeja ON pedidos.pedido (aprobador_pendiente_id, fecha_envio)
    WHERE estado = 'EN_APROBACION';
-- "Mis pedidos" (R13): por creador, fecha de registro descendente, con filtro opcional por estado.
CREATE INDEX ix_pedido_creador_fecha ON pedidos.pedido (creador_id, fecha_registro DESC);
CREATE INDEX ix_pedido_creador_estado_fecha ON pedidos.pedido (creador_id, estado, fecha_registro DESC);

CREATE TABLE pedidos.linea_pedido (
    pedido_id       uuid           NOT NULL REFERENCES pedidos.pedido (id),
    posicion        integer        NOT NULL,
    descripcion     varchar(200)   NOT NULL,
    cantidad        integer        NOT NULL,
    precio_unitario numeric(9, 2)  NOT NULL,
    subtotal        numeric(9, 2)  NOT NULL,
    PRIMARY KEY (pedido_id, posicion),
    CONSTRAINT ck_linea_posicion CHECK (posicion BETWEEN 1 AND 50),
    CONSTRAINT ck_linea_cantidad CHECK (cantidad BETWEEN 1 AND 9999),
    CONSTRAINT ck_linea_precio CHECK (precio_unitario > 0)
);

CREATE TABLE pedidos.aprobacion (
    pedido_id    uuid          NOT NULL REFERENCES pedidos.pedido (id),
    nivel        varchar(10)   NOT NULL,
    orden        smallint      NOT NULL,
    aprobador_id varchar(100)  NOT NULL,
    decision     varchar(10),
    texto        varchar(500),
    instante     timestamptz,
    PRIMARY KEY (pedido_id, nivel),
    CONSTRAINT ck_aprobacion_nivel CHECK (nivel IN ('JEFE', 'GERENTE')),
    CONSTRAINT ck_aprobacion_decision CHECK (decision IN ('APROBADO', 'RECHAZADO'))
);

-- Idempotencia del registro (FR-005, R9).
CREATE TABLE pedidos.solicitud_registro (
    usuario_id     varchar(100)  NOT NULL,
    clave          varchar(100)  NOT NULL,
    hash_contenido varchar(64)   NOT NULL,
    pedido_id      uuid          NOT NULL REFERENCES pedidos.pedido (id),
    respuesta      jsonb         NOT NULL,
    instante       timestamptz   NOT NULL,
    CONSTRAINT uq_solicitud_registro UNIQUE (usuario_id, clave)
);

-- Permisos del usuario de la aplicación (T015): solo lo necesario.
GRANT USAGE ON SCHEMA pedidos TO ${app_user};
GRANT SELECT, INSERT, UPDATE, DELETE ON pedidos.pedido, pedidos.linea_pedido, pedidos.aprobacion
    TO ${app_user};
GRANT SELECT, INSERT ON pedidos.solicitud_registro TO ${app_user};
GRANT USAGE, SELECT ON SEQUENCE pedidos.numero_pedido_seq TO ${app_user};
