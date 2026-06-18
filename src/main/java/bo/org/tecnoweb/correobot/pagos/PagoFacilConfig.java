package bo.org.tecnoweb.correobot.pagos;

public class PagoFacilConfig {

    public static final String BASE_URL = obtener(
            "PAGOFACIL_BASE_URL",
            "https://masterqr.pagofacil.com.bo/api/services/v2"
    );
    public static final String TOKEN_SERVICE = obtener("PAGOFACIL_TOKEN_SERVICE", "");
    public static final String TOKEN_SECRET = obtener("PAGOFACIL_TOKEN_SECRET", "");
    public static final String COMMERCE_ID = obtener("PAGOFACIL_COMMERCE_ID", "");
    public static final String CALLBACK_URL = obtener("PAGOFACIL_CALLBACK_URL", "");
    public static final int PAYMENT_METHOD = 34;
    public static final int CURRENCY_BOB = 2;

    private PagoFacilConfig() {
    }

    public static String validarAutenticacion() {
        if (TOKEN_SERVICE.isBlank()) {
            return "Falta configurar PAGOFACIL_TOKEN_SERVICE.";
        }
        if (TOKEN_SECRET.isBlank()) {
            return "Falta configurar PAGOFACIL_TOKEN_SECRET.";
        }
        return null;
    }

    public static String validarGeneracion() {
        String errorAutenticacion = validarAutenticacion();
        if (errorAutenticacion != null) {
            return errorAutenticacion;
        }
        if (CALLBACK_URL.isBlank()) {
            return "Falta configurar PAGOFACIL_CALLBACK_URL con una URL HTTPS publica.";
        }
        return null;
    }

    private static String obtener(String nombre, String valorDefecto) {
        String valor = System.getenv(nombre);
        return valor == null || valor.isBlank() ? valorDefecto : valor.trim();
    }
}
