-- ============================================================================
-- V2: Catalogo controlado de marcas, evolucion contable de armazones y cristales
-- ============================================================================

-- Funcion IMMUTABLE para normalizar claves de marcas (sin tildes, espacios ni guiones)
CREATE OR REPLACE FUNCTION f_marca_clave(text)
RETURNS text AS $$
    SELECT regexp_replace(lower(f_unaccent(trim($1))), '[^a-z0-9]', '', 'g');
$$ LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT;

-- 1. Tabla maestra de marcas controladas
CREATE TABLE marcas (
    id                BIGSERIAL   PRIMARY KEY,
    nombre            VARCHAR(80) NOT NULL,
    clave_normalizada VARCHAR(80) GENERATED ALWAYS AS (f_marca_clave(nombre)) STORED,
    aplica_armazones  BOOLEAN     NOT NULL DEFAULT TRUE,
    aplica_cristales  BOOLEAN     NOT NULL DEFAULT FALSE,
    aplica_sol        BOOLEAN     NOT NULL DEFAULT FALSE,
    activo            BOOLEAN     NOT NULL DEFAULT TRUE,
    creado_en         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_marcas_clave_normalizada
    ON marcas (clave_normalizada);

CREATE INDEX idx_marcas_nombre_trgm
    ON marcas USING GIN (lower(f_unaccent(nombre)) gin_trgm_ops);

-- 2. Evolucion de armazones (marca_id FK, costo unitario CLP y ubicacion SALA_VENTA/BODEGA)
ALTER TABLE armazones
    ADD COLUMN marca_id  BIGINT,
    ADD COLUMN costo     NUMERIC(10,0) NOT NULL DEFAULT 0 CHECK (costo >= 0),
    ADD COLUMN ubicacion VARCHAR(20)   NOT NULL DEFAULT 'SALA_VENTA';

-- Migrar automaticamente marcas ya existentes en armazones sin perdida de datos
INSERT INTO marcas (nombre, aplica_armazones)
SELECT DISTINCT ON (f_marca_clave(marca)) trim(marca), TRUE
FROM armazones
WHERE trim(marca) <> ''
ORDER BY f_marca_clave(marca), id ASC
ON CONFLICT (clave_normalizada) DO NOTHING;

UPDATE armazones a
SET marca_id = m.id,
    marca = m.nombre
FROM marcas m
WHERE m.clave_normalizada = f_marca_clave(a.marca);

ALTER TABLE armazones
    ALTER COLUMN marca_id SET NOT NULL,
    ADD CONSTRAINT fk_armazones_marca FOREIGN KEY (marca_id) REFERENCES marcas(id),
    ADD CONSTRAINT chk_armazones_ubicacion CHECK (ubicacion IN ('SALA_VENTA', 'BODEGA'));

CREATE INDEX idx_armazones_marca_id ON armazones (marca_id);
CREATE INDEX idx_armazones_ubicacion ON armazones (ubicacion);

-- Reemplazar indice de unicidad de V1 para usar marca_id e incluir ubicacion
DROP INDEX IF EXISTS uq_armazones_activo_identidad;
CREATE UNIQUE INDEX uq_armazones_activo_identidad_v2
    ON armazones (
        marca_id,
        lower(f_unaccent(codigo_modelo)),
        lower(f_unaccent(variante)),
        ubicacion
    )
    WHERE activo = TRUE;

-- Trigger para propagar renombrado de marca a armazones.marca (mantiene texto_busqueda sincronizado)
CREATE OR REPLACE FUNCTION trg_sync_marca_nombre()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.nombre IS DISTINCT FROM OLD.nombre THEN
        UPDATE armazones
        SET marca = NEW.nombre,
            actualizado_en = NOW()
        WHERE marca_id = NEW.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_marcas_sync_nombre
    AFTER UPDATE OF nombre ON marcas
    FOR EACH ROW
    EXECUTE FUNCTION trg_sync_marca_nombre();

-- 3. Tabla de cristales opticos
CREATE TABLE cristales (
    id              BIGSERIAL     PRIMARY KEY,
    marca_id        BIGINT        REFERENCES marcas(id),
    material        VARCHAR(20)   NOT NULL CHECK (material IN ('ORGANICO', 'MINERAL', 'POLICARBONATO', 'TRIVEX')),
    indice          NUMERIC(4,2)  CHECK (indice IS NULL OR (indice >= 1.45 AND indice <= 1.95)),
    base_optica     VARCHAR(20)   NOT NULL DEFAULT 'BLANCO' CHECK (base_optica IN ('BLANCO', 'FOTO_GRIS', 'FOTO_CAFE', 'SOLAR')),
    tratamientos    TEXT[]        NOT NULL DEFAULT ARRAY[]::TEXT[],
    esfera          NUMERIC(5,2)  NOT NULL CHECK (esfera >= -20.00 AND esfera <= 20.00 AND MOD((esfera * 100)::INT, 25) = 0),
    cilindro        NUMERIC(5,2)  NOT NULL DEFAULT 0.00 CHECK (cilindro >= -10.00 AND cilindro <= 10.00 AND MOD((cilindro * 100)::INT, 25) = 0),
    tipo_optico     VARCHAR(12)   GENERATED ALWAYS AS (
        CASE
            WHEN cilindro = 0 THEN 'ESFERICO'
            WHEN esfera = 0 THEN 'CILINDRICO'
            ELSE 'COMBINADO'
        END
    ) STORED,
    diametro        SMALLINT      CHECK (diametro IS NULL OR (diametro >= 50 AND diametro <= 85)),
    nombre_producto VARCHAR(80)   NOT NULL DEFAULT '',
    costo           NUMERIC(10,0) NOT NULL DEFAULT 0 CHECK (costo >= 0),
    precio_venta    NUMERIC(10,0) CHECK (precio_venta IS NULL OR precio_venta >= 0),
    stock           INTEGER       NOT NULL DEFAULT 0 CHECK (stock >= 0),
    activo          BOOLEAN       NOT NULL DEFAULT TRUE,
    version         INTEGER       NOT NULL DEFAULT 0,
    actualizado_en  TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

-- Indice B-Tree compuesto para busqueda instantanea por receta y transposicion optica
CREATE INDEX idx_cristales_receta
    ON cristales (esfera, cilindro, material)
    WHERE activo = TRUE;

-- Indice GIN para filtrar combinaciones de tratamientos (ej. FA + AR)
CREATE INDEX idx_cristales_tratamientos_gin
    ON cristales USING GIN (tratamientos);

CREATE INDEX idx_cristales_actualizado_en
    ON cristales (actualizado_en DESC);

-- Unicidad logica sobre cristales activos
CREATE UNIQUE INDEX uq_cristales_activo_sku
    ON cristales (
        material,
        coalesce(indice, 0),
        base_optica,
        tratamientos,
        esfera,
        cilindro,
        coalesce(diametro, 0),
        coalesce(marca_id, 0),
        lower(f_unaccent(nombre_producto))
    )
    WHERE activo = TRUE;

-- 4. Auditoria ligera de movimientos de cristales
CREATE TABLE movimientos_cristales (
    id               BIGSERIAL    PRIMARY KEY,
    cristal_id       BIGINT       NOT NULL REFERENCES cristales(id),
    usuario          VARCHAR(50)  NOT NULL,
    delta            INTEGER      NOT NULL,
    stock_resultante INTEGER      NOT NULL CHECK (stock_resultante >= 0),
    origen           VARCHAR(20)  NOT NULL,
    nota             VARCHAR(200),
    creado_en        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_mov_cristales_creado_en ON movimientos_cristales (creado_en DESC);
CREATE INDEX idx_mov_cristales_cristal_id ON movimientos_cristales (cristal_id);
