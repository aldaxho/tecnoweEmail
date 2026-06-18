package bo.org.tecnoweb.correobot.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import bo.org.tecnoweb.correobot.db.ConexionBD;

import org.mindrot.jbcrypt.BCrypt;

public class ClienteDAO {

    public String listarClientes() {
        String sql = """
                SELECT c.id, c.ci, c.nombre, c.apellido, c.telefono, c.genero,
                       c.fecha_nacimiento, c.direccion, u.email
                FROM clientes c
                JOIN usuarios u ON u.id = c.usuario_id
                ORDER BY c.nombre, c.apellido
                """;

        StringBuilder resultado = new StringBuilder("Listando clientes:\n\n");

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            boolean hayDatos = false;

            while (rs.next()) {
                hayDatos = true;
                resultado.append(formatearCliente(rs));
                resultado.append("-----------------------------\n");
            }

            if (!hayDatos) {
                resultado.append("No existen clientes registrados.");
            }
        } catch (Exception e) {
            resultado.append("Error al listar clientes:\n");
            resultado.append(e.getMessage());
        }

        return resultado.toString();
    }

    public String crearCliente(
            String nombre,
            String apellido,
            String ci,
            String genero,
            String fechaNacimiento,
            String email,
            String password,
            String rol
    ) {
        String existente = buscarUsuarioExistente(email, ci);
        if (existente != null) {
            return existente;
        }

        String insertarRol = """
                INSERT INTO roles (nombre, descripcion)
                VALUES (?, ?)
                ON CONFLICT (nombre) DO NOTHING
                """;
        String insertarUsuario = """
                INSERT INTO usuarios (nombre, email, password, esta_activo, rol_id)
                VALUES (?, ?, ?, TRUE, (SELECT id FROM roles WHERE nombre = ?))
                RETURNING id
                """;
        String insertarCliente = """
                INSERT INTO clientes (
                    usuario_id, nombre, apellido, ci, genero, fecha_nacimiento
                )
                VALUES (?, ?, ?, ?, ?, ?::date)
                RETURNING id
                """;

        try (Connection con = ConexionBD.conectar()) {
            con.setAutoCommit(false);

            try (PreparedStatement psRol = con.prepareStatement(insertarRol)) {
                psRol.setString(1, rol);
                psRol.setString(2, "Rol " + rol + " creado por correo");
                psRol.executeUpdate();
            }

            int usuarioId;
            try (PreparedStatement psUsuario = con.prepareStatement(insertarUsuario)) {
                psUsuario.setString(1, nombre + " " + apellido);
                psUsuario.setString(2, email);
                psUsuario.setString(3, BCrypt.hashpw(password, BCrypt.gensalt()));
                psUsuario.setString(4, rol);

                try (ResultSet rs = psUsuario.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("No se pudo crear el usuario.");
                    }
                    usuarioId = rs.getInt("id");
                }
            }

            int clienteId;
            try (PreparedStatement psCliente = con.prepareStatement(insertarCliente)) {
                psCliente.setInt(1, usuarioId);
                psCliente.setString(2, nombre);
                psCliente.setString(3, apellido);
                psCliente.setString(4, ci);
                psCliente.setString(5, genero);
                psCliente.setString(6, fechaNacimiento);

                try (ResultSet rs = psCliente.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("No se pudo crear el cliente.");
                    }
                    clienteId = rs.getInt("id");
                }
            }

            con.commit();

            return """
                    Exito: cliente creado correctamente.

                    ID Cliente: %s
                    Nombre: %s
                    Apellido: %s
                    CI: %s
                    Genero: %s
                    Fecha nacimiento: %s
                    Email: %s
                    Rol: %s
                    Password temporal: %s
                    """.formatted(
                    clienteId,
                    nombre,
                    apellido,
                    ci,
                    genero,
                    fechaNacimiento,
                    email,
                    rol,
                    password
            );
        } catch (Exception e) {
            return "Error al crear cliente:\n" + e.getMessage();
        }
    }

    private String buscarUsuarioExistente(String email, String ci) {
        String sql = """
                SELECT u.email, r.nombre AS rol, c.id AS cliente_id, c.ci
                FROM usuarios u
                LEFT JOIN roles r ON r.id = u.rol_id
                LEFT JOIN clientes c ON c.usuario_id = u.id
                WHERE LOWER(u.email) = LOWER(?)
                   OR c.ci = ?
                LIMIT 1
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);
            ps.setString(2, ci);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                return """
                        Error en CREATECLIENTES: la cuenta ya existe.

                        Email registrado: %s
                        CI registrado: %s
                        ID Cliente: %s
                        Rol actual: %s

                        Para la defensa puede continuar usando ese correo y enviar HELP.
                        Si queria probar el alta nuevamente, use otro correo o cambie el CI.
                        """.formatted(
                        rs.getString("email"),
                        valor(rs.getString("ci")),
                        valor(rs.getString("cliente_id")),
                        valor(rs.getString("rol"))
                );
            }
        } catch (Exception e) {
            return "Error al verificar duplicados:\n" + e.getMessage();
        }
    }

    public boolean esAdministrador(String email) {
        String sql = """
                SELECT 1
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                WHERE LOWER(u.email) = LOWER(?)
                  AND r.nombre = 'administrador'
                  AND u.esta_activo = TRUE
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private String formatearCliente(ResultSet rs) throws Exception {
        return """
                ID: %s
                CI: %s
                Nombre: %s
                Apellido: %s
                Telefono: %s
                Genero: %s
                Fecha nacimiento: %s
                Direccion: %s
                Email: %s
                """.formatted(
                rs.getString("id"),
                rs.getString("ci"),
                rs.getString("nombre"),
                rs.getString("apellido"),
                rs.getString("telefono"),
                rs.getString("genero"),
                rs.getString("fecha_nacimiento"),
                rs.getString("direccion"),
                rs.getString("email")
        );
    }

    private String valor(String valor) {
        return valor == null || valor.isBlank() ? "No asignado" : valor;
    }
}
