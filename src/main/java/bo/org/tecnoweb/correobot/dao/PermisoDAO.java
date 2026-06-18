package bo.org.tecnoweb.correobot.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import java.util.Set;

import bo.org.tecnoweb.correobot.db.ConexionBD;

public class PermisoDAO {

    public String obtenerRol(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }

        String sql = """
                SELECT r.nombre AS rol
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                WHERE LOWER(u.email) = LOWER(?)
                  AND u.esta_activo = TRUE
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("rol") : null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    public Set<String> listarPermisos(String email) {
        Set<String> permisos = new LinkedHashSet<>();

        if (email == null || email.isBlank()) {
            return permisos;
        }

        String rol = obtenerRol(email);
        if (rol == null) {
            return permisos;
        }

        if ("administrador".equalsIgnoreCase(rol)) {
            permisos.add("administrar_sistema");
            permisos.add("crear_clientes");
            permisos.add("listar_clientes");
            permisos.add("gestionar_mascotas");
            permisos.add("listar_mascotas");
            permisos.add("gestionar_productos");
            permisos.add("listar_productos");
            permisos.add("gestionar_inventarios");
            permisos.add("listar_inventarios");
            permisos.add("gestionar_ventas");
            permisos.add("listar_ventas");
            permisos.add("gestionar_compras");
            permisos.add("listar_compras");
            permisos.add("gestionar_pagos");
            permisos.add("ver_reportes");
            return permisos;
        }

        String sql = """
                SELECT p.nombre
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                JOIN roles_permisos rp ON rp.rol_id = r.id
                JOIN permisos p ON p.id = rp.permiso_id
                WHERE LOWER(u.email) = LOWER(?)
                  AND u.esta_activo = TRUE
                ORDER BY p.nombre
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    permisos.add(rs.getString("nombre"));
                }
            }
        } catch (Exception e) {
            permisos.clear();
        }

        return permisos;
    }

    public boolean tienePermiso(String email, String permiso) {
        if (permiso == null || permiso.isBlank()) {
            return true;
        }

        if (email == null || email.isBlank()) {
            return false;
        }

        String sql = """
                SELECT r.nombre AS rol
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                WHERE LOWER(u.email) = LOWER(?)
                  AND u.esta_activo = TRUE
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }

                if ("administrador".equalsIgnoreCase(rs.getString("rol"))) {
                    return true;
                }
            }
        } catch (Exception e) {
            return false;
        }

        String sqlPermiso = """
                SELECT 1
                FROM usuarios u
                JOIN roles r ON r.id = u.rol_id
                JOIN roles_permisos rp ON rp.rol_id = r.id
                JOIN permisos p ON p.id = rp.permiso_id
                WHERE LOWER(u.email) = LOWER(?)
                  AND u.esta_activo = TRUE
                  AND p.nombre = ?
                """;

        try (Connection con = ConexionBD.conectar();
             PreparedStatement ps = con.prepareStatement(sqlPermiso)) {

            ps.setString(1, email);
            ps.setString(2, permiso);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception e) {
            return false;
        }
    }
}
