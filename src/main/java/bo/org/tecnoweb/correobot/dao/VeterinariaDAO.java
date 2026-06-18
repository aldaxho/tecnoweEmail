package bo.org.tecnoweb.correobot.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import bo.org.tecnoweb.correobot.db.ConexionBD;

public class VeterinariaDAO {

    public String listarMascotas() {
        return listarMascotas(null, false);
    }

    public String listarMascotas(String email, boolean soloPropias) {
        String sql = """
                SELECT m.id, m.nombre, m.peso, m.color, m.fecha_nacimiento, m.url_foto,
                       c.nombre AS cliente_nombre, c.apellido AS cliente_apellido,
                       r.nombre AS raza
                FROM mascotas m
                LEFT JOIN clientes c ON c.id = m.cliente_id
                LEFT JOIN usuarios u ON u.id = c.usuario_id
                LEFT JOIN razas r ON r.id = m.raza_id
                WHERE (?::boolean = FALSE OR LOWER(u.email) = LOWER(?))
                ORDER BY m.nombre
                """;
        return listar(sql, ps -> {
            ps.setBoolean(1, soloPropias);
            ps.setString(2, email);
        }, rs -> """
                ID: %s
                Nombre: %s
                Peso: %s
                Color: %s
                Fecha nacimiento: %s
                Foto: %s
                Cliente: %s %s
                Raza: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("nombre"),
                rs.getString("peso"),
                rs.getString("color"),
                rs.getString("fecha_nacimiento"),
                rs.getString("url_foto"),
                rs.getString("cliente_nombre"),
                rs.getString("cliente_apellido"),
                rs.getString("raza")
        ), soloPropias ? "Listando mis mascotas" : "Listando mascotas",
                soloPropias ? "No tiene mascotas registradas." : "No existen mascotas registradas.");
    }

    public String crearMascota(
            String nombre,
            String peso,
            String color,
            String fechaNacimiento,
            String urlFoto,
            String clienteId,
            String razaId
    ) {
        String sql = """
                INSERT INTO mascotas (nombre, peso, color, fecha_nacimiento, url_foto, cliente_id, raza_id)
                VALUES (?, ?::float, ?, ?::date, ?, ?::int, ?::int)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, nombre);
            ps.setString(2, peso);
            ps.setString(3, color);
            ps.setString(4, fechaNacimiento);
            ps.setString(5, urlFoto);
            ps.setString(6, clienteId);
            ps.setString(7, razaId);
        }, "mascota creada correctamente");
    }

    public String crearEspecie(String nombre) {
        String sql = "INSERT INTO especies (nombre) VALUES (?) RETURNING id";
        return insertarConId(sql, ps -> ps.setString(1, nombre), "especie creada correctamente");
    }

    public String crearRaza(String nombre, String especieId) {
        String sql = "INSERT INTO razas (nombre, especie_id) VALUES (?, ?::int) RETURNING id";
        return insertarConId(sql, ps -> {
            ps.setString(1, nombre);
            ps.setString(2, especieId);
        }, "raza creada correctamente");
    }

    public String listarMedicamentos() {
        String sql = """
                SELECT p.id, p.nombre, p.dosificacion, p.fabricante, p.fecha_vencimiento,
                       p.sustancia_controlada, c.nombre AS categoria
                FROM productos p
                LEFT JOIN categorias c ON c.id = p.categoria_id
                ORDER BY p.nombre
                """;
        return listar(sql, rs -> """
                ID: %s
                Nombre: %s
                Dosificacion: %s
                Fabricante: %s
                Vencimiento: %s
                Controlado: %s
                Categoria: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("nombre"),
                rs.getString("dosificacion"),
                rs.getString("fabricante"),
                rs.getString("fecha_vencimiento"),
                rs.getString("sustancia_controlada"),
                rs.getString("categoria")
        ), "Listando medicamentos", "No existen medicamentos registrados.");
    }

    public String crearMedicamento(
            String nombre,
            String dosificacion,
            String fabricante,
            String fechaVencimiento,
            String sustanciaControlada,
            String categoriaId
    ) {
        String sql = """
                INSERT INTO productos (
                    nombre, dosificacion, fabricante, fecha_vencimiento,
                    sustancia_controlada, categoria_id
                )
                VALUES (?, ?, ?, ?::date, ?::boolean, ?::int)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, nombre);
            ps.setString(2, dosificacion);
            ps.setString(3, fabricante);
            ps.setString(4, normalizarFecha(fechaVencimiento));
            ps.setString(5, normalizarBooleano(sustanciaControlada));
            ps.setString(6, categoriaId);
        }, "medicamento creado correctamente");
    }

    public String crearCategoria(String nombre) {
        String sql = "INSERT INTO categorias (nombre) VALUES (?) RETURNING id";
        return insertarConId(sql, ps -> ps.setString(1, nombre), "categoria creada correctamente");
    }

    public String crearAlmacen(String nombre, String ubicacion, String descripcion) {
        String sql = """
                INSERT INTO almacenes (nombre, ubicacion, descripcion)
                VALUES (?, ?, ?)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, nombre);
            ps.setString(2, ubicacion);
            ps.setString(3, descripcion);
        }, "almacen creado correctamente");
    }

    public String crearProveedor(
            String nombre,
            String pais,
            String telefono,
            String email,
            String direccion
    ) {
        String sql = """
                INSERT INTO proveedores (nombre, pais, telefono, email, direccion)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, nombre);
            ps.setString(2, pais);
            ps.setString(3, telefono);
            ps.setString(4, email);
            ps.setString(5, direccion);
        }, "proveedor creado correctamente");
    }

    public String crearInventario(String productoId, String almacenId, String stock, String precio) {
        String sql = """
                INSERT INTO inventarios (producto_id, almacen_id, stock, precio)
                VALUES (?::int, ?::int, ?::int, ?::float)
                ON CONFLICT (producto_id, almacen_id)
                DO UPDATE SET stock = EXCLUDED.stock, precio = EXCLUDED.precio,
                              actualizado_en = CURRENT_TIMESTAMP
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, productoId);
            ps.setString(2, almacenId);
            ps.setString(3, stock);
            ps.setString(4, precio);
        }, "inventario creado o actualizado correctamente");
    }

    public String listarInventarios() {
        String sql = """
                SELECT i.id, p.nombre AS producto, a.nombre AS almacen, i.stock, i.precio
                FROM inventarios i
                JOIN productos p ON p.id = i.producto_id
                JOIN almacenes a ON a.id = i.almacen_id
                ORDER BY p.nombre, a.nombre
                """;
        return listar(sql, rs -> """
                ID: %s
                Producto: %s
                Almacen: %s
                Stock: %s
                Precio: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("producto"),
                rs.getString("almacen"),
                rs.getString("stock"),
                rs.getString("precio")
        ), "Listando inventarios", "No existen inventarios registrados.");
    }

    public String listarNotasVentas() {
        return listarNotasVentas(null, false);
    }

    public String listarNotasVentas(String email, boolean soloPropias) {
        String sql = """
                SELECT nv.id, nv.fecha_venta, nv.monto_total, nv.estado,
                       c.nombre, c.apellido
                FROM notas_venta nv
                LEFT JOIN clientes c ON c.id = nv.cliente_id
                LEFT JOIN usuarios u ON u.id = c.usuario_id
                WHERE (?::boolean = FALSE OR LOWER(u.email) = LOWER(?))
                ORDER BY nv.fecha_venta DESC
                """;
        return listar(sql, ps -> {
            ps.setBoolean(1, soloPropias);
            ps.setString(2, email);
        }, rs -> """
                ID: %s
                Fecha: %s
                Cliente: %s %s
                Total: %s
                Estado: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("fecha_venta"),
                rs.getString("nombre"),
                rs.getString("apellido"),
                rs.getString("monto_total"),
                rs.getString("estado")
        ), soloPropias ? "Listando mis notas de venta" : "Listando notas de venta",
                soloPropias ? "No tiene notas de venta registradas." : "No existen notas de venta registradas.");
    }

    public String crearNotaVenta(String clienteId, String usuarioId, String consultaId, String montoTotal) {
        String sql = """
                INSERT INTO notas_venta (cliente_id, usuario_id, consulta_id, monto_total, estado)
                VALUES (?::int, ?::int, NULLIF(?, '')::int, ?::float, 'pendiente')
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, clienteId);
            ps.setString(2, usuarioId);
            ps.setString(3, consultaId);
            ps.setString(4, montoTotal);
        }, "nota de venta creada correctamente");
    }

    public String listarNotasCompras() {
        String sql = """
                SELECT nc.id, nc.fecha_compra, nc.monto_total,
                       p.nombre AS proveedor, a.nombre AS almacen
                FROM notas_compra nc
                LEFT JOIN proveedores p ON p.id = nc.proveedor_id
                LEFT JOIN almacenes a ON a.id = nc.almacen_id
                ORDER BY nc.fecha_compra DESC
                """;
        return listar(sql, rs -> """
                ID: %s
                Fecha: %s
                Proveedor: %s
                Almacen: %s
                Total: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("fecha_compra"),
                rs.getString("proveedor"),
                rs.getString("almacen"),
                rs.getString("monto_total")
        ), "Listando notas de compra", "No existen notas de compra registradas.");
    }

    public String crearNotaCompra(String proveedorId, String almacenId, String usuarioId, String montoTotal) {
        String sql = """
                INSERT INTO notas_compra (proveedor_id, almacen_id, usuario_id, monto_total)
                VALUES (?::int, ?::int, ?::int, ?::float)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, proveedorId);
            ps.setString(2, almacenId);
            ps.setString(3, usuarioId);
            ps.setString(4, montoTotal);
        }, "nota de compra creada correctamente");
    }

    public String listarComprasPorMes() {
        String sql = """
                SELECT TO_CHAR(fecha_compra, 'YYYY-MM') AS mes,
                       COUNT(*) AS cantidad,
                       COALESCE(SUM(monto_total), 0) AS total
                FROM notas_compra
                GROUP BY TO_CHAR(fecha_compra, 'YYYY-MM')
                ORDER BY mes DESC
                """;
        return listar(sql, rs -> """
                Mes: %s
                Cantidad: %s
                Total: %s
                """.formatted(
                rs.getString("mes"),
                rs.getString("cantidad"),
                rs.getString("total")
        ), "Compras por mes", "No existen compras registradas.");
    }

    public String listarComprasPorProveedor() {
        String sql = """
                SELECT COALESCE(p.nombre, 'Sin proveedor') AS proveedor,
                       COUNT(*) AS cantidad,
                       COALESCE(SUM(nc.monto_total), 0) AS total
                FROM notas_compra nc
                LEFT JOIN proveedores p ON p.id = nc.proveedor_id
                GROUP BY p.nombre
                ORDER BY total DESC
                """;
        return listar(sql, rs -> """
                Proveedor: %s
                Cantidad: %s
                Total: %s
                """.formatted(
                rs.getString("proveedor"),
                rs.getString("cantidad"),
                rs.getString("total")
        ), "Compras por proveedor", "No existen compras registradas.");
    }

    public String listarVentasPorCliente() {
        String sql = """
                SELECT COALESCE(c.nombre || ' ' || c.apellido, 'Sin cliente') AS cliente,
                       COUNT(*) AS cantidad,
                       COALESCE(SUM(nv.monto_total), 0) AS total
                FROM notas_venta nv
                LEFT JOIN clientes c ON c.id = nv.cliente_id
                GROUP BY c.nombre, c.apellido
                ORDER BY total DESC
                """;
        return listar(sql, rs -> """
                Cliente: %s
                Cantidad: %s
                Total: %s
                """.formatted(
                rs.getString("cliente"),
                rs.getString("cantidad"),
                rs.getString("total")
        ), "Ventas por cliente", "No existen ventas registradas.");
    }

    public String listarVentasPorMes() {
        String sql = """
                SELECT TO_CHAR(fecha_venta, 'YYYY-MM') AS mes,
                       COUNT(*) AS cantidad,
                       COALESCE(SUM(monto_total), 0) AS total
                FROM notas_venta
                GROUP BY TO_CHAR(fecha_venta, 'YYYY-MM')
                ORDER BY mes DESC
                """;
        return listar(sql, rs -> """
                Mes: %s
                Cantidad: %s
                Total: %s
                """.formatted(
                rs.getString("mes"),
                rs.getString("cantidad"),
                rs.getString("total")
        ), "Ventas por mes", "No existen ventas registradas.");
    }

    public String registrarPagoQrPendiente(
            String monto,
            String transaccion,
            String notaVentaId
    ) {
        String sql = """
                INSERT INTO pagos (
                    monto, metodo_pago, tipo_pago, id_transaccion_externa, nota_venta_id
                )
                VALUES (?::float, 'qr', 'contado', ?, ?::int)
                RETURNING id
                """;
        return insertarConId(sql, ps -> {
            ps.setString(1, monto);
            ps.setString(2, transaccion);
            ps.setString(3, notaVentaId);
        }, "pago QR registrado correctamente");
    }

    public int marcarNotaVentaPagadaPorTransaccion(String transaccion) {
        String sql = """
                UPDATE notas_venta nv
                SET estado = 'pagada'
                FROM pagos p
                WHERE p.nota_venta_id = nv.id
                  AND p.id_transaccion_externa = ?
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, transaccion);
            return ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Error marcando nota de venta pagada:");
            e.printStackTrace();
            return 0;
        }
    }

    private String listar(String sql, Formateador formateador, String titulo, String vacio) {
        return listar(sql, ps -> {
        }, formateador, titulo, vacio);
    }

    private String listar(
            String sql,
            Preparador preparador,
            Formateador formateador,
            String titulo,
            String vacio
    ) {
        StringBuilder resultado = new StringBuilder(titulo).append(":\n\n");

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            preparador.preparar(ps);

            try (ResultSet rs = ps.executeQuery()) {

                boolean hayDatos = false;
                while (rs.next()) {
                    hayDatos = true;
                    resultado.append(formateador.formatear(rs));
                    resultado.append("-----------------------------\n");
                }

                if (!hayDatos) {
                    resultado.append(vacio);
                }
            }
        } catch (Exception e) {
            resultado.append("Error:\n").append(e.getMessage());
        }

        return resultado.toString();
    }

    private String insertarConId(String sql, Preparador preparador, String mensajeExito) {
        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            preparador.preparar(ps);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Error: no se pudo completar la operacion.";
                }

                return "Exito: " + mensajeExito + ".\nID generado: " + rs.getString("id");
            }
        } catch (Exception e) {
            return "Error:\n" + e.getMessage();
        }
    }

    private String normalizarBooleano(String valor) {
        return "1".equals(valor) || "true".equalsIgnoreCase(valor) || "si".equalsIgnoreCase(valor)
                ? "true"
                : "false";
    }

    private String normalizarFecha(String valor) {
        if (valor != null && valor.matches("\\d{2}-\\d{2}-\\d{4}")) {
            return valor.substring(6, 10) + "-" + valor.substring(3, 5) + "-" + valor.substring(0, 2);
        }
        return valor;
    }

    private interface Preparador {
        void preparar(PreparedStatement ps) throws Exception;
    }

    private interface Formateador {
        String formatear(ResultSet rs) throws Exception;
    }
}
