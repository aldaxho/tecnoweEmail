-- Configuracion inicial para comandos por correo.
-- Ejecutar despues de 001_migrar_persona_a_clientes.sql y 002_crear_tablas_veterinaria.sql.
--
-- Este script NO crea los usuarios de prueba de la captura.
-- Solo deja listo:
--   1. Roles base.
--   2. Permisos por comando.
--   3. Asignacion de permisos por rol.
--   4. Administrador inicial reconocido por correo:
--      copaaldair23@gmail.com
--
-- Los demas usuarios deben crearse enviando correos con CREATECLIENTES[...],
-- asi se prueba el flujo real y se envia el correo de bienvenida.

BEGIN;

INSERT INTO roles (nombre, descripcion)
VALUES
    ('administrador', 'Propietario o administrador de la clinica'),
    ('veterinario', 'Profesional veterinario'),
    ('cliente', 'Cliente o propietario de mascota')
ON CONFLICT (nombre) DO UPDATE
SET descripcion = EXCLUDED.descripcion,
    actualizado_en = CURRENT_TIMESTAMP;

CREATE TABLE IF NOT EXISTS permisos (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE,
    descripcion TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS roles_permisos (
    rol_id INT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permiso_id INT NOT NULL REFERENCES permisos(id) ON DELETE CASCADE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (rol_id, permiso_id)
);

INSERT INTO permisos (nombre, descripcion)
VALUES
    ('administrar_sistema', 'Acceso a comandos administrativos y compatibilidad persona'),
    ('crear_clientes', 'Crear clientes'),
    ('listar_clientes', 'Listar clientes'),
    ('gestionar_mascotas', 'Crear especies, razas y mascotas'),
    ('listar_mascotas', 'Listar mascotas'),
    ('gestionar_productos', 'Crear categorias y medicamentos'),
    ('listar_productos', 'Listar medicamentos'),
    ('gestionar_inventarios', 'Crear almacenes, proveedores e inventarios'),
    ('listar_inventarios', 'Listar inventarios'),
    ('gestionar_ventas', 'Crear notas de venta'),
    ('listar_ventas', 'Listar notas de venta'),
    ('gestionar_compras', 'Crear notas de compra'),
    ('listar_compras', 'Listar notas de compra'),
    ('gestionar_pagos', 'Generar y consultar pagos QR'),
    ('ver_reportes', 'Ver reportes y estadisticas')
ON CONFLICT (nombre) DO NOTHING;

-- Usuario administrador inicial.
-- El password queda como marcador porque este bot autoriza por correo remitente,
-- no por login. Las cuentas creadas por CREATECLIENTES si guardan password BCrypt real.
INSERT INTO usuarios (nombre, email, password, esta_activo, rol_id)
VALUES (
    'Aldair Copa Condo',
    'copaaldair23@gmail.com',
    'ADMIN_INICIAL_SOLO_PARA_COMANDOS_CORREO',
    TRUE,
    (SELECT id FROM roles WHERE nombre = 'administrador')
)
ON CONFLICT (email) DO UPDATE
SET nombre = EXCLUDED.nombre,
    rol_id = EXCLUDED.rol_id,
    esta_activo = TRUE,
    actualizado_en = CURRENT_TIMESTAMP;

-- Administrador: todos los permisos.
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permisos p
WHERE r.nombre = 'administrador'
ON CONFLICT DO NOTHING;

-- Veterinario: gestion operativa y reportes, sin administracion del sistema.
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
JOIN permisos p ON p.nombre IN (
    'listar_clientes',
    'gestionar_mascotas',
    'listar_mascotas',
    'gestionar_productos',
    'listar_productos',
    'gestionar_inventarios',
    'listar_inventarios',
    'gestionar_ventas',
    'listar_ventas',
    'gestionar_pagos',
    'ver_reportes'
)
WHERE r.nombre = 'veterinario'
ON CONFLICT DO NOTHING;

-- Cliente: registro, consulta de listados utiles y pagos.
INSERT INTO roles_permisos (rol_id, permiso_id)
SELECT r.id, p.id
FROM roles r
JOIN permisos p ON p.nombre IN (
    'listar_mascotas',
    'listar_ventas',
    'gestionar_pagos'
)
WHERE r.nombre = 'cliente'
ON CONFLICT DO NOTHING;

-- Alineacion estricta del rol cliente: solo datos propios y pagos.
DELETE FROM roles_permisos rp
USING roles r, permisos p
WHERE rp.rol_id = r.id
  AND rp.permiso_id = p.id
  AND r.nombre = 'cliente'
  AND p.nombre IN ('crear_clientes', 'listar_productos');

COMMIT;
