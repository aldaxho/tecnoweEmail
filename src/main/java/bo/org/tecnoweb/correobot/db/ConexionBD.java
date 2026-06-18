package bo.org.tecnoweb.correobot.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import bo.org.tecnoweb.correobot.config.Config;

public class ConexionBD {

    public static Connection conectar() throws SQLException {

        String url = "jdbc:postgresql://" + Config.DB_HOST + ":" + Config.DB_PORT + "/" + Config.DB_NAME;

        return DriverManager.getConnection(
                url,
                Config.DB_USER,
                Config.DB_PASS
        );
    }
}
