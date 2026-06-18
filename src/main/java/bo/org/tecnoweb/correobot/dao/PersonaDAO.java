package bo.org.tecnoweb.correobot.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import bo.org.tecnoweb.correobot.db.ConexionBD;

import org.mindrot.jbcrypt.BCrypt;

public class PersonaDAO {

    public String listarPersonas() {
        StringBuilder resultado = new StringBuilder();
        String sql = """
                SELECT c.ci,
                       c.nombre AS nombres,
                       c.apellido AS apellidos,
                       r.nombre AS tipo,
                       c.telefono,
                       c.telefono AS celular,
                       u.email AS correo
                FROM clientes c
                JOIN usuarios u ON u.id = c.usuario_id
                LEFT JOIN roles r ON r.id = u.rol_id
                ORDER BY c.nombre, c.apellido
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            resultado.append("Listando las personas:\n\n");

            boolean hayDatos = false;

            while (rs.next()) {
                hayDatos = true;
                resultado.append(formatearPersona(rs));
                resultado.append("-----------------------------\n");
            }

            if (!hayDatos) {
                resultado.append("No existen personas registradas.");
            }

        } catch (Exception e) {
            resultado.append("Error al listar personas:\n");
            resultado.append(e.getMessage());
        }

        return resultado.toString();
    }

    public String insertarPersona(
            String ci,
            String nombres,
            String apellidos,
            String tipo,
            String telefono,
            String celular,
            String correo
    ) {
        String insertarUsuario = """
                INSERT INTO usuarios (nombre, email, password, esta_activo, rol_id)
                VALUES (?, ?, ?, TRUE, (SELECT id FROM roles WHERE nombre = ?))
                RETURNING id
                """;
        String insertarCliente = """
                INSERT INTO clientes (usuario_id, nombre, apellido, ci, telefono)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection con = ConexionBD.conectar()) {
            con.setAutoCommit(false);

            int usuarioId;
            try (PreparedStatement psUsuario = con.prepareStatement(insertarUsuario)) {
                psUsuario.setString(1, nombres + " " + apellidos);
                psUsuario.setString(2, normalizarCorreo(correo, ci));
                psUsuario.setString(3, BCrypt.hashpw(generarPasswordTemporal(nombres, ci), BCrypt.gensalt()));
                psUsuario.setString(4, normalizarRol(tipo));

                try (ResultSet rs = psUsuario.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("No se pudo crear el usuario.");
                    }
                    usuarioId = rs.getInt("id");
                }
            }

            try (PreparedStatement psCliente = con.prepareStatement(insertarCliente)) {
                psCliente.setInt(1, usuarioId);
                psCliente.setString(2, nombres);
                psCliente.setString(3, apellidos);
                psCliente.setString(4, ci);
                psCliente.setString(5, telefonoPreferido(telefono, celular));
                psCliente.executeUpdate();
            }

            con.commit();

            return "Exito: persona insertada correctamente.\n\n"
                    + formatearPersona(ci, nombres, apellidos, tipo, telefono, celular, correo);

        } catch (Exception e) {
            return "Error al insertar persona:\n" + e.getMessage();
        }
    }

    public String buscarPersona(String ci) {
        String sql = """
                SELECT c.ci,
                       c.nombre AS nombres,
                       c.apellido AS apellidos,
                       r.nombre AS tipo,
                       c.telefono,
                       c.telefono AS celular,
                       u.email AS correo
                FROM clientes c
                JOIN usuarios u ON u.id = c.usuario_id
                LEFT JOIN roles r ON r.id = u.rol_id
                WHERE c.ci = ?
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, ci);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "No se encontro una persona con CI: " + ci;
                }

                return formatearPersona(rs);
            }
        } catch (Exception e) {
            return "Error al buscar persona:\n" + e.getMessage();
        }
    }

    public String actualizarPersona(
            String ci,
            String nombres,
            String apellidos,
            String tipo,
            String telefono,
            String celular,
            String correo
    ) {
        String sql = """
                UPDATE clientes c
                SET nombre = ?,
                    apellido = ?,
                    telefono = ?,
                    actualizado_en = CURRENT_TIMESTAMP
                FROM usuarios u
                WHERE u.id = c.usuario_id
                  AND c.ci = ?
                RETURNING u.id
                """;
        String actualizarUsuario = """
                UPDATE usuarios
                SET nombre = ?,
                    email = ?,
                    rol_id = (SELECT id FROM roles WHERE nombre = ?),
                    actualizado_en = CURRENT_TIMESTAMP
                WHERE id = ?
                """;

        try (Connection con = ConexionBD.conectar()) {
            con.setAutoCommit(false);

            int usuarioId;
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, nombres);
                ps.setString(2, apellidos);
                ps.setString(3, telefonoPreferido(telefono, celular));
                ps.setString(4, ci);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        con.rollback();
                        return "No se encontro una persona con CI: " + ci;
                    }
                    usuarioId = rs.getInt("id");
                }
            }

            try (PreparedStatement psUsuario = con.prepareStatement(actualizarUsuario)) {
                psUsuario.setString(1, nombres + " " + apellidos);
                psUsuario.setString(2, normalizarCorreo(correo, ci));
                psUsuario.setString(3, normalizarRol(tipo));
                psUsuario.setInt(4, usuarioId);
                psUsuario.executeUpdate();
            }

            con.commit();

            return "Exito: persona actualizada correctamente.\n\n"
                    + formatearPersona(ci, nombres, apellidos, tipo, telefono, celular, correo);
        } catch (Exception e) {
            return "Error al actualizar persona:\n" + e.getMessage();
        }
    }

    public String eliminarPersona(String ci) {
        String sql = """
                DELETE FROM usuarios u
                USING clientes c
                WHERE c.usuario_id = u.id
                  AND c.ci = ?
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, ci);

            int filasEliminadas = ps.executeUpdate();
            if (filasEliminadas == 0) {
                return "No se encontro una persona con CI: " + ci;
            }

            return "Exito: persona con CI " + ci + " eliminada correctamente.";
        } catch (Exception e) {
            return "Error al eliminar persona:\n" + e.getMessage();
        }
    }

    private String formatearPersona(ResultSet rs) throws SQLException {
        return formatearPersona(
                rs.getString("ci"),
                rs.getString("nombres"),
                rs.getString("apellidos"),
                rs.getString("tipo"),
                rs.getString("telefono"),
                rs.getString("celular"),
                rs.getString("correo")
        );
    }

    private String formatearPersona(
            String ci,
            String nombres,
            String apellidos,
            String tipo,
            String telefono,
            String celular,
            String correo
    ) {
        return """
                CI: %s
                Nombres: %s
                Apellidos: %s
                Tipo: %s
                Telefono: %s
                Celular: %s
                Correo: %s
                """.formatted(ci, nombres, apellidos, tipo, telefono, celular, correo);
    }

    private String normalizarRol(String tipo) {
        if (tipo == null) {
            return "cliente";
        }

        String rol = tipo.trim().toLowerCase();
        if (rol.equals("administrador") || rol.equals("veterinario") || rol.equals("cliente")) {
            return rol;
        }

        return "cliente";
    }

    private String normalizarCorreo(String correo, String ci) {
        if (correo == null || correo.isBlank()) {
            return ci + "@sin-correo.local";
        }

        return correo.trim().toLowerCase();
    }

    private String telefonoPreferido(String telefono, String celular) {
        if (celular != null && !celular.isBlank()) {
            return celular;
        }

        return telefono;
    }

    private String generarPasswordTemporal(String nombres, String ci) {
        String base = nombres == null || nombres.isBlank()
                ? "usuario"
                : nombres.trim().toLowerCase().replaceAll("[^a-z0-9]", "");

        if (base.length() > 8) {
            base = base.substring(0, 8);
        }

        String numeros = ci == null ? "2026" : ci.replaceAll("[^0-9]", "");
        if (numeros.length() > 4) {
            numeros = numeros.substring(numeros.length() - 4);
        }
        if (numeros.isBlank()) {
            numeros = "2026";
        }

        return base + numeros + "!";
    }
}
