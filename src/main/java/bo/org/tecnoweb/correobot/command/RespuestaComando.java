package bo.org.tecnoweb.correobot.command;

public record RespuestaComando(
        String texto,
        String html,
        byte[] adjunto,
        String nombreAdjunto,
        String tipoAdjunto
) {

    public static RespuestaComando soloTexto(String texto) {
        return new RespuestaComando(texto, null, null, null, null);
    }

    public static RespuestaComando conHtml(String texto, String html) {
        return new RespuestaComando(texto, html, null, null, null);
    }

    public static RespuestaComando conAdjunto(
            String texto,
            byte[] adjunto,
            String nombreAdjunto,
            String tipoAdjunto
    ) {
        return new RespuestaComando(texto, null, adjunto, nombreAdjunto, tipoAdjunto);
    }

    public boolean tieneAdjunto() {
        return adjunto != null && adjunto.length > 0;
    }

    public boolean tieneHtml() {
        return html != null && !html.isBlank();
    }
}
