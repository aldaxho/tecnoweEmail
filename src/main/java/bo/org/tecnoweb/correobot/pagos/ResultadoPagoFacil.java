package bo.org.tecnoweb.correobot.pagos;

public record ResultadoPagoFacil(
        boolean exitoso,
        String mensaje,
        String transaccionId,
        String estado,
        byte[] qrPng
) {

    public static ResultadoPagoFacil error(String mensaje) {
        return new ResultadoPagoFacil(false, mensaje, null, null, null);
    }
}
