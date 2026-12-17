-- ============================================================================
-- V3: Evolucion de armazones (tipo/material), borradores preliminares de edicion
--     y lotes de modificacion con snapshots previos (historial + reversion)
-- ============================================================================

-- 1. Nuevos atributos de clasificacion en armazones (compatibles con filas existentes)
ALTER TABLE armazones
    ADD COLUMN tipo_armazon     VARCHAR(15) NOT NULL DEFAULT 'OPTICO'
        CHECK (tipo_armazon IN ('OPTICO', 'SOL')),
    ADD COLUMN material_armazon VARCHAR(20) NOT NULL DEFAULT 'NO_ESPECIFICADO'
        CHECK (material_armazon IN ('ACETATO', 'METALICO', 'TITANIO', 'TR90', 'MIXTO', 'NO_ESPECIFICADO'));

CREATE INDEX idx_armazones_tipo ON armazones (tipo_armazon);
CREATE INDEX idx_armazones_material ON armazones (material_armazon);

-- 2. Borradores preliminares (autoguardado de emergencia y guardado manual antes de finalizar)
CREATE TABLE borradores_edicion (
    id              BIGSERIAL   PRIMARY KEY,
    usuario         VARCHAR(50) NOT NULL,
    ambito          VARCHAR(20) NOT NULL CHECK (ambito IN ('CRISTALES', 'ARMAZONES')),
    filtros_json    JSONB       NOT NULL DEFAULT '{}'::jsonb,
    cambios_json    JSONB       NOT NULL DEFAULT '{}'::jsonb,
    actualizado_en  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_borradores_usuario_ambito UNIQUE (usuario, ambito)
);

-- 3. Historial de lotes de modificacion manual con snapshots del estado anterior y posterior
CREATE TABLE lotes_modificacion (
    id                      BIGSERIAL    PRIMARY KEY,
    ambito                  VARCHAR(20)  NOT NULL CHECK (ambito IN ('CRISTALES', 'ARMAZONES')),
    usuario                 VARCHAR(50)  NOT NULL,
    filtros_aplicados       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    total_items_modificados INTEGER      NOT NULL,
    delta_neto              INTEGER      NOT NULL,
    revertido               BOOLEAN      NOT NULL DEFAULT FALSE,
    revertido_en            TIMESTAMPTZ,
    revertido_por           VARCHAR(50),
    nota                    VARCHAR(250),
    creado_en               TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE lotes_modificacion_detalle (
    id               BIGSERIAL    PRIMARY KEY,
    lote_id          BIGINT       NOT NULL REFERENCES lotes_modificacion(id) ON DELETE CASCADE,
    entidad_id       BIGINT       NOT NULL,
    etiqueta         VARCHAR(180) NOT NULL,
    estado_anterior  JSONB,
    estado_posterior JSONB        NOT NULL,
    delta_stock      INTEGER      NOT NULL,
    stock_anterior   INTEGER      NOT NULL,
    stock_resultante INTEGER      NOT NULL
);

CREATE INDEX idx_lotes_mod_creado_en ON lotes_modificacion (creado_en DESC);
CREATE INDEX idx_lotes_mod_ambito ON lotes_modificacion (ambito, creado_en DESC);
CREATE INDEX idx_lotes_det_lote_id ON lotes_modificacion_detalle (lote_id);
