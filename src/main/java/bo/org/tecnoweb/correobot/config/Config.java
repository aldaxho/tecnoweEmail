package bo.org.tecnoweb.correobot.config;

public class Config {

    public static final String HOST = obtener("CORREOBOT_HOST", "mail.tecnoweb.org.bo");

    public static final String USER = obtener("CORREOBOT_MAIL_USER", "grupo23sa");

    public static final String EMAIL = obtener("CORREOBOT_MAIL_EMAIL", "grupo23sa@tecnoweb.org.bo");

    public static final String PASS = obtener("CORREOBOT_MAIL_PASS", "grup023grup023*");

    public static final String POP3_HOST = obtener("CORREOBOT_POP3_HOST", HOST);
    public static final String SMTP_HOST = obtener("CORREOBOT_SMTP_HOST", HOST);

    public static final int POP3_PORT = obtenerEntero("CORREOBOT_POP3_PORT", 110);
    public static final int SMTP_PORT = obtenerEntero("CORREOBOT_SMTP_PORT", 25);
    public static final int INTERVALO_LECTURA_SEGUNDOS = obtenerEntero("CORREOBOT_INTERVALO_SEGUNDOS", 30);
    public static final int CALLBACK_HTTP_PORT = obtenerEntero("CORREOBOT_CALLBACK_PORT", 8080);

    /*conexion de la base de datos*/
    
    public static final String DB_HOST = obtener("CORREOBOT_DB_HOST", HOST);
    public static final String DB_NAME = obtener("CORREOBOT_DB_NAME", "db_grupo23sa");
    public static final String DB_USER = obtener("CORREOBOT_DB_USER", USER);
    public static final String DB_PASS = obtener("CORREOBOT_DB_PASS", PASS);
    public static final int DB_PORT = obtenerEntero("CORREOBOT_DB_PORT", 5432);

    private Config() {
    }

    private static String obtener(String nombre, String valorDefecto) {
        String valor = System.getenv(nombre);
        return valor == null || valor.isBlank() ? valorDefecto : valor.trim();
    }

    private static int obtenerEntero(String nombre, int valorDefecto) {
        String valor = System.getenv(nombre);
        if (valor == null || valor.isBlank()) {
            return valorDefecto;
        }

        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            return valorDefecto;
        }
    }
}
