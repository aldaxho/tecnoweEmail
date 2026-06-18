-- Tablas restantes segun Grupo23SA.docx.
-- Ejecutar despues de 001_migrar_persona_a_clientes.sql.

BEGIN;

CREATE TABLE IF NOT EXISTS especies (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS razas (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    especie_id INT REFERENCES especies(id) ON DELETE CASCADE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mascotas (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    peso FLOAT,
    color VARCHAR(50),
    genero VARCHAR(20),
    fecha_nacimiento DATE,
    url_foto TEXT,
    cliente_id INT REFERENCES clientes(id) ON DELETE CASCADE,
    raza_id INT REFERENCES razas(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS categorias (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS proveedores (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    pais VARCHAR(255),
    telefono VARCHAR(50),
    email VARCHAR(255),
    direccion VARCHAR(255),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS almacenes (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    ubicacion VARCHAR(255),
    descripcion TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS productos (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    dosificacion VARCHAR(50),
    fabricante VARCHAR(255),
    fecha_vencimiento DATE,
    sustancia_controlada BOOLEAN DEFAULT FALSE,
    categoria_id INT REFERENCES categorias(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inventarios (
    id SERIAL PRIMARY KEY,
    stock INT NOT NULL DEFAULT 0,
    precio FLOAT NOT NULL,
    producto_id INT REFERENCES productos(id) ON DELETE CASCADE,
    almacen_id INT REFERENCES almacenes(id) ON DELETE CASCADE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (producto_id, almacen_id)
);

CREATE TABLE IF NOT EXISTS servicios (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    descripcion TEXT,
    precio FLOAT NOT NULL,
    esta_activo BOOLEAN DEFAULT TRUE,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS consultas_medicas (
    id SERIAL PRIMARY KEY,
    fecha DATE NOT NULL,
    hora TIME,
    motivo TEXT NOT NULL,
    diagnostico TEXT,
    costo_consulta FLOAT DEFAULT 0,
    estado VARCHAR(50) DEFAULT 'reservada',
    mascota_id INT REFERENCES mascotas(id) ON DELETE CASCADE,
    usuario_id INT REFERENCES usuarios(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS consulta_servicios (
    id SERIAL PRIMARY KEY,
    consulta_id INT REFERENCES consultas_medicas(id) ON DELETE CASCADE,
    servicio_id INT REFERENCES servicios(id),
    cantidad INT DEFAULT 1,
    precio FLOAT NOT NULL,
    notas TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tratamientos (
    id SERIAL PRIMARY KEY,
    consulta_id INT REFERENCES consultas_medicas(id) ON DELETE CASCADE,
    producto_id INT REFERENCES productos(id),
    cantidad INT DEFAULT 1,
    instrucciones_dosis TEXT,
    notas TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS vacunas (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    duracion_dias INT,
    notas TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS historial_vacunacion (
    id SERIAL PRIMARY KEY,
    mascota_id INT REFERENCES mascotas(id) ON DELETE CASCADE,
    vacuna_id INT REFERENCES vacunas(id),
    fecha_aplicacion DATE NOT NULL DEFAULT CURRENT_DATE,
    fecha_proxima DATE,
    aplicado_por INT REFERENCES usuarios(id),
    notas TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notas_venta (
    id SERIAL PRIMARY KEY,
    fecha_venta TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    monto_total FLOAT NOT NULL,
    estado VARCHAR(50) DEFAULT 'pendiente',
    cliente_id INT REFERENCES clientes(id),
    usuario_id INT REFERENCES usuarios(id),
    consulta_id INT REFERENCES consultas_medicas(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS detalles_nota_venta (
    id SERIAL PRIMARY KEY,
    nota_venta_id INT REFERENCES notas_venta(id) ON DELETE CASCADE,
    producto_id INT REFERENCES productos(id),
    cantidad INT NOT NULL,
    precio_venta FLOAT NOT NULL,
    subtotal FLOAT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notas_compra (
    id SERIAL PRIMARY KEY,
    fecha_compra DATE DEFAULT CURRENT_DATE,
    monto_total FLOAT NOT NULL,
    proveedor_id INT REFERENCES proveedores(id),
    almacen_id INT REFERENCES almacenes(id),
    usuario_id INT REFERENCES usuarios(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS detalles_nota_compra (
    id SERIAL PRIMARY KEY,
    nota_compra_id INT REFERENCES notas_compra(id) ON DELETE CASCADE,
    producto_id INT REFERENCES productos(id),
    cantidad INT NOT NULL,
    precio_compra FLOAT NOT NULL,
    subtotal FLOAT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS pagos (
    id SERIAL PRIMARY KEY,
    fecha_pago TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    monto FLOAT NOT NULL,
    metodo_pago VARCHAR(50) NOT NULL,
    tipo_pago VARCHAR(50) DEFAULT 'contado',
    id_transaccion_externa VARCHAR(100),
    nota_venta_id INT REFERENCES notas_venta(id) ON DELETE CASCADE,
    usuario_id INT REFERENCES usuarios(id),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS cuotas_credito (
    id SERIAL PRIMARY KEY,
    pago_id INT REFERENCES pagos(id) ON DELETE CASCADE,
    numero_cuota INT NOT NULL,
    fecha_vencimiento DATE NOT NULL,
    monto FLOAT NOT NULL,
    fecha_pago DATE,
    estado VARCHAR(50) DEFAULT 'pendiente',
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMIT;
