package bo.org.tecnoweb.correobot.pagos;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class PagoFacilClient {

    private static final Set<String> CAMPOS_TOKEN = Set.of(
            "accesstoken", "access_token", "token"
    );
    private static final Set<String> CAMPOS_QR = Set.of(
            "qr", "qrbase64", "qr_base64", "qrcode", "qrimage", "image"
    );
    private static final Set<String> CAMPOS_TRANSACCION = Set.of(
            "pagofaciltransactionid", "transactionid", "transaction_id", "idtransaction"
    );
    private static final Set<String> CAMPOS_ESTADO = Set.of(
            "status", "state", "estado", "transactionstatus"
    );
    private static final Set<String> CAMPOS_MENSAJE = Set.of(
            "message", "mensaje", "detail", "error"
    );

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    private final ObjectMapper json = new ObjectMapper();

    public ResultadoPagoFacil generarQr(
            String ci,
            String nombre,
            String telefono,
            String correo,
            String monto,
            String concepto
    ) {
        String errorConfig = PagoFacilConfig.validarGeneracion();
        if (errorConfig != null) {
            return ResultadoPagoFacil.error(errorConfig);
        }

        try {
            String accessToken = autenticar();
            String numeroPago = crearNumeroPago();

            ObjectNode detalle = json.createObjectNode();
            detalle.put("serial", 1);
            detalle.put("product", concepto);
            detalle.put("quantity", 1);
            detalle.put("price", Double.parseDouble(monto));
            detalle.put("discount", 0);
            detalle.put("total", Double.parseDouble(monto));

            ArrayNode detalles = json.createArrayNode();
            detalles.add(detalle);

            ObjectNode solicitud = json.createObjectNode();
            solicitud.put("paymentMethod", PagoFacilConfig.PAYMENT_METHOD);
            solicitud.put("clientName", nombre);
            solicitud.put("documentType", 1);
            solicitud.put("documentId", ci);
            solicitud.put("phoneNumber", telefono);
            solicitud.put("email", correo);
            solicitud.put("paymentNumber", numeroPago);
            solicitud.put("amount", Double.parseDouble(monto));
            solicitud.put("currency", PagoFacilConfig.CURRENCY_BOB);
            solicitud.put("clientCode", ci);
            solicitud.put("callbackUrl", PagoFacilConfig.CALLBACK_URL);
            solicitud.set("orderDetail", detalles);

            JsonNode respuesta = postJson("/generate-qr", solicitud, accessToken);
            String qrBase64 = buscarTexto(respuesta, CAMPOS_QR);
            String transaccionId = buscarTexto(respuesta, CAMPOS_TRANSACCION);
            String mensaje = buscarTexto(respuesta, CAMPOS_MENSAJE);

            if (qrBase64 == null || qrBase64.isBlank()) {
                return ResultadoPagoFacil.error(
                        mensaje == null ? "PagoFacil no devolvio la imagen QR." : mensaje
                );
            }

            if (transaccionId == null || !transaccionId.matches("\\d+")) {
                return ResultadoPagoFacil.error(
                        "PagoFacil genero el QR, pero no devolvio un ID de transaccion valido."
                );
            }

            byte[] qrPng = decodificarBase64(qrBase64);
            return new ResultadoPagoFacil(
                    true,
                    mensaje == null ? "QR generado correctamente." : mensaje,
                    transaccionId,
                    "PENDIENTE",
                    qrPng
            );
        } catch (Exception e) {
            return ResultadoPagoFacil.error("Error comunicando con PagoFacil: " + e.getMessage());
        }
    }

    public ResultadoPagoFacil consultarEstado(String transaccionId) {
        String errorConfig = PagoFacilConfig.validarAutenticacion();
        if (errorConfig != null) {
            return ResultadoPagoFacil.error(errorConfig);
        }

        try {
            String accessToken = autenticar();
            ObjectNode solicitud = json.createObjectNode();
            solicitud.put("pagofacilTransactionId", Long.parseLong(transaccionId));

            JsonNode respuesta = postJson("/query-transaction", solicitud, accessToken);
            String estado = buscarTexto(respuesta, CAMPOS_ESTADO);
            String mensaje = buscarTexto(respuesta, CAMPOS_MENSAJE);

            return new ResultadoPagoFacil(
                    true,
                    mensaje == null ? "Estado consultado correctamente." : mensaje,
                    transaccionId,
                    estado == null ? "DESCONOCIDO" : estado,
                    null
            );
        } catch (Exception e) {
            return ResultadoPagoFacil.error("Error consultando PagoFacil: " + e.getMessage());
        }
    }

    private String autenticar() throws Exception {
        HttpRequest solicitud = HttpRequest.newBuilder()
                .uri(URI.create(PagoFacilConfig.BASE_URL + "/login"))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("tcTokenService", PagoFacilConfig.TOKEN_SERVICE)
                .header("tcTokenSecret", PagoFacilConfig.TOKEN_SECRET)
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();

        JsonNode respuesta = enviar(solicitud);
        String token = buscarTexto(respuesta, CAMPOS_TOKEN);
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("La autenticacion no devolvio accessToken.");
        }
        return token;
    }

    private JsonNode postJson(String ruta, JsonNode cuerpo, String accessToken) throws Exception {
        HttpRequest solicitud = HttpRequest.newBuilder()
                .uri(URI.create(PagoFacilConfig.BASE_URL + ruta))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + accessToken)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                .build();

        return enviar(solicitud);
    }

    private JsonNode enviar(HttpRequest solicitud) throws Exception {
        HttpResponse<String> respuesta = http.send(
                solicitud,
                HttpResponse.BodyHandlers.ofString()
        );

        if (respuesta.statusCode() < 200 || respuesta.statusCode() >= 300) {
            throw new IllegalStateException(
                    "HTTP " + respuesta.statusCode() + ": " + limitar(respuesta.body())
            );
        }

        return json.readTree(respuesta.body());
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

    private byte[] decodificarBase64(String valor) {
        int separador = valor.indexOf(',');
        String contenido = valor.startsWith("data:") && separador >= 0
                ? valor.substring(separador + 1)
                : valor;
        return Base64.getMimeDecoder().decode(contenido);
    }

    private String crearNumeroPago() {
        return "CB-" + Instant.now().toEpochMilli() + "-"
                + UUID.randomUUID().toString().substring(0, 8);
    }

    private String limitar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.length() <= 500 ? texto : texto.substring(0, 500);
    }
}
