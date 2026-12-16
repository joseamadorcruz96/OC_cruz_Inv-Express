-- ============================================================================
-- V1: Esquema inicial de Optica Cruz - Inventario Express
-- Incluye busqueda predictiva (pg_trgm + unaccent) y auditoria ligera de stock
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;

-- Wrapper IMMUTABLE requerido por PostgreSQL para columnas generadas e indices
CREATE OR REPLACE FUNCTION f_unaccent(text)
RETURNS text AS $$
    SELECT public.unaccent('public.unaccent', $1);
$$ LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT;

CREATE TABLE armazones (
    id              BIGSERIAL     PRIMARY KEY,
    marca           VARCHAR(80)   NOT NULL,
    codigo_modelo   VARCHAR(80)   NOT NULL,
    variante        VARCHAR(120)  NOT NULL DEFAULT '',
    precio          NUMERIC(10,0) NOT NULL CHECK (precio >= 0),
    stock           INTEGER       NOT NULL DEFAULT 0 CHECK (stock >= 0),
    proveedor       VARCHAR(80),
    activo          BOOLEAN       NOT NULL DEFAULT TRUE,
    version         INTEGER       NOT NULL DEFAULT 0,
    actualizado_en  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    texto_busqueda  TEXT GENERATED ALWAYS AS (
        lower(f_unaccent(marca || ' ' || codigo_modelo || ' ' || coalesce(variante, '')))
    ) STORED
);

-- Indice GIN con trigramas para busqueda predictiva ultrarrapida y tolerante a errores
CREATE INDEX idx_armazones_texto_trgm
    ON armazones USING GIN (texto_busqueda gin_trgm_ops);

-- Indice para ultimos modificados y delta-sync hacia Room (Android)
CREATE INDEX idx_armazones_actualizado_en
    ON armazones (actualizado_en DESC);

-- Evita duplicar la misma combinacion marca + codigo_modelo + variante en registros activos
CREATE UNIQUE INDEX uq_armazones_activo_identidad
    ON armazones (
        lower(f_unaccent(marca)),
        lower(f_unaccent(codigo_modelo)),
        lower(f_unaccent(variante))
    )
    WHERE activo = TRUE;

-- Auditoria ligera de movimientos de stock (habilita historial diario y "Deshacer")
CREATE TABLE movimientos_stock (
    id               BIGSERIAL    PRIMARY KEY,
    armazon_id       BIGINT       NOT NULL REFERENCES armazones(id),
    usuario          VARCHAR(50)  NOT NULL,
    delta            INTEGER      NOT NULL,
    stock_resultante INTEGER      NOT NULL CHECK (stock_resultante >= 0),
    origen           VARCHAR(20)  NOT NULL,
    nota             VARCHAR(200),
    creado_en        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_movimientos_creado_en
    ON movimientos_stock (creado_en DESC);

CREATE INDEX idx_movimientos_armazon_id
    ON movimientos_stock (armazon_id);
