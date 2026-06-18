package bo.org.tecnoweb.correobot.pagos;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import bo.org.tecnoweb.correobot.dao.VeterinariaDAO;

public class PagoFacilCallbackServer {

    private static final String RUTA_CALLBACK = "/callback/pagofacil";
    private static final Set<String> CAMPOS_TRANSACCION = Set.of(
            "pagofaciltransactionid", "transactionid", "transaction_id", "idtransaction"
    );
    private static final Set<String> CAMPOS_ESTADO = Set.of(
            "status", "state", "estado", "transactionstatus"
    );

    private final ObjectMapper json = new ObjectMapper();
    private final VeterinariaDAO veterinariaDAO = new VeterinariaDAO();
    private final int puerto;
    private HttpServer server;

    public PagoFacilCallbackServer(int puerto) {
        this.puerto = puerto;
    }

    public void iniciar() {
        try {
            server = HttpServer.create(new InetSocketAddress(puerto), 0);
            server.createContext(RUTA_CALLBACK, this::manejarCallback);
            server.setExecutor(Executors.newFixedThreadPool(2));
            server.start();
            System.out.println("Callback PagoFacil iniciado en http://localhost:" + puerto + RUTA_CALLBACK);
        } catch (IOException e) {
            System.out.println("No se pudo iniciar el callback de PagoFacil:");
            e.printStackTrace();
        }
    }

    private void manejarCallback(HttpExchange exchange) throws IOException {
        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            responder(exchange, 200, "Callback PagoFacil activo");
            return;
        }

        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            responder(exchange, 405, "Metodo no permitido");
            return;
        }

        String cuerpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        System.out.println("Callback PagoFacil recibido:");
        System.out.println(cuerpo);

        try {
            JsonNode payload = cuerpo.isBlank() ? json.createObjectNode() : json.readTree(cuerpo);
            String transaccion = buscarTexto(payload, CAMPOS_TRANSACCION);
            String estado = buscarTexto(payload, CAMPOS_ESTADO);

            if (transaccion == null || transaccion.isBlank()) {
                responder(exchange, 400, "No se encontro ID de transaccion");
                return;
            }

            if (esEstadoPagado(estado)) {
                int actualizadas = veterinariaDAO.marcarNotaVentaPagadaPorTransaccion(transaccion);
                System.out.println("Notas de venta actualizadas por callback: " + actualizadas);
            } else {
                System.out.println("Callback recibido sin estado pagado. Estado: " + estado);
            }

            responder(exchange, 200, "OK");
        } catch (Exception e) {
            System.out.println("Error procesando callback PagoFacil:");
            e.printStackTrace();
            responder(exchange, 500, "Error procesando callback");
        }
    }

    private boolean esEstadoPagado(String estado) {
        if (estado == null) {
            return false;
        }

        String normalizado = estado.trim().toLowerCase(Locale.ROOT);
        return normalizado.contains("pagad")
                || normalizado.contains("aprob")
                || normalizado.contains("confirm")
                || normalizado.contains("complet")
                || normalizado.contains("success")
                || normalizado.equals("1");
    }

    private String buscarTexto(JsonNode nodo, Set<String> nombres) {
        if (nodo == null) {
            return null;
        }

        if (nodo.isObject()) {
            Iterator<java.util.Map.Entry<String, JsonNode>> campos = nodo.fields();
            while (campos.hasNext()) {
                java.util.Map.Entry<String, JsonNode> campo = campos.next();
                String nombre = campo.getKey().toLowerCase(Locale.ROOT);
                JsonNode valor = campo.getValue();

                if (nombres.contains(nombre) && valor.isValueNode()) {
                    return valor.asText();
                }

                String encontrado = buscarTexto(valor, nombres);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        } else if (nodo.isArray()) {
            for (JsonNode elemento : nodo) {
                String encontrado = buscarTexto(elemento, nombres);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        return null;
    }

    private void responder(HttpExchange exchange, int estadoHttp, String texto) throws IOException {
        byte[] bytes = texto.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(estadoHttp, bytes.length);
        try (OutputStream salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}
