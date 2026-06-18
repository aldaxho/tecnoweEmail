-- Migracion inicial para alinear CorreoBot con Grupo23SA.docx.
-- Ejecutar una sola vez desde pgAdmin o psql.
--
-- Objetivo:
-- 1. Conservar la tabla antigua persona como persona_backup.
-- 2. Crear roles, usuarios y clientes segun la documentacion.
-- 3. Migrar datos antiguos de persona_backup hacia usuarios/clientes cuando existan.

BEGIN;

DO $$
BEGIN
    IF to_regclass('public.persona') IS NOT NULL
       AND to_regclass('public.persona_backup') IS NULL THEN
        ALTER TABLE persona RENAME TO persona_backup;
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS roles (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE,
    descripcion TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS usuarios (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    esta_activo BOOLEAN DEFAULT TRUE,
    rol_id INT REFERENCES roles(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS clientes (
    id SERIAL PRIMARY KEY,
    usuario_id INT REFERENCES usuarios(id) ON DELETE CASCADE,
    nombre VARCHAR(255) NOT NULL,
    apellido VARCHAR(255) NOT NULL,
    ci VARCHAR(30) UNIQUE,
    telefono VARCHAR(50),
    genero VARCHAR(50),
    fecha_nacimiento DATE,
    direccion VARCHAR(255),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE clientes ADD COLUMN IF NOT EXISTS ci VARCHAR(30);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS telefono VARCHAR(50);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS genero VARCHAR(50);
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS fecha_nacimiento DATE;
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS direccion VARCHAR(255);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'clientes_ci_unique'
    ) THEN
        ALTER TABLE clientes
        ADD CONSTRAINT clientes_ci_unique UNIQUE (ci);
    END IF;
END $$;

INSERT INTO roles (nombre, descripcion)
VALUES
    ('administrador', 'Propietario o administrador de la clinica'),
    ('veterinario', 'Profesional veterinario'),
    ('cliente', 'Cliente o propietario de mascota')
ON CONFLICT (nombre) DO NOTHING;

-- Migracion opcional desde la tabla antigua.
-- Como persona no tenia password ni fecha_nacimiento, se usan valores temporales.
DO $$
BEGIN
    IF to_regclass('public.persona_backup') IS NOT NULL THEN
        INSERT INTO usuarios (nombre, email, password, esta_activo, rol_id)
        SELECT
            COALESCE(NULLIF(TRIM(nombres || ' ' || apellidos), ''), ci),
            COALESCE(NULLIF(correo, ''), ci || '@sin-correo.local'),
            md5(ci),
            TRUE,
            (SELECT id FROM roles WHERE nombre = 'cliente')
        FROM persona_backup
        ON CONFLICT (email) DO NOTHING;

        INSERT INTO clientes (
            usuario_id, nombre, apellido, ci, telefono, genero, fecha_nacimiento
        )
        SELECT
            u.id,
            p.nombres,
            p.apellidos,
            p.ci,
            COALESCE(NULLIF(p.celular, ''), NULLIF(p.telefono, '')),
            NULL,
            NULL
        FROM persona_backup p
        JOIN usuarios u
          ON u.email = COALESCE(NULLIF(p.correo, ''), p.ci || '@sin-correo.local')
        ON CONFLICT (ci) DO NOTHING;
    END IF;
END $$;

COMMIT;
