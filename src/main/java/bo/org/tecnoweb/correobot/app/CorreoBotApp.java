package bo.org.tecnoweb.correobot.app;

import java.sql.Connection;

import bo.org.tecnoweb.correobot.config.Config;
import bo.org.tecnoweb.correobot.db.ConexionBD;
import bo.org.tecnoweb.correobot.mail.LectorCorreo;
import bo.org.tecnoweb.correobot.pagos.PagoFacilCallbackServer;

public class CorreoBotApp {

    public static void main(String[] args) {
        probarConexionBaseDatos();

        PagoFacilCallbackServer callbackServer = new PagoFacilCallbackServer(Config.CALLBACK_HTTP_PORT);
        callbackServer.iniciar();

        LectorCorreo lector = new LectorCorreo();

        System.out.println("Servidor de correo iniciado.");
        System.out.println("Intervalo de lectura: "
                + Config.INTERVALO_LECTURA_SEGUNDOS + " segundos.");
        System.out.println("Use Stop en Eclipse para detener el servidor.");

        while (!Thread.currentThread().isInterrupted()) {
            System.out.println("--------------------------------");
            System.out.println("Revisando mensajes...");
            lector.leerCorreos();

            try {
                Thread.sleep(Config.INTERVALO_LECTURA_SEGUNDOS * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        System.out.println("Servidor de correo detenido.");
    }

    private static void probarConexionBaseDatos() {
        try (Connection con = ConexionBD.conectar()) {
            System.out.println("Conexion a PostgreSQL exitosa.");
        } catch (Exception e) {
            System.out.println("Error conectando a PostgreSQL:");
            e.printStackTrace();
        }
    }
}
