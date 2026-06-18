package bo.org.tecnoweb.correobot.mail;

import java.util.Properties;

import bo.org.tecnoweb.correobot.command.ProcesadorComandos;
import bo.org.tecnoweb.correobot.command.RespuestaComando;
import bo.org.tecnoweb.correobot.config.Config;

import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.internet.InternetAddress;

public class LectorCorreo {

    private final ProcesadorComandos procesador = new ProcesadorComandos();
    private final EnviadorCorreo enviador = new EnviadorCorreo();

    public void leerCorreos() {
        Store store = null;
        Folder inbox = null;

        try {
            Properties props = new Properties();

            props.put("mail.pop3.host", Config.POP3_HOST);
            props.put("mail.pop3.port", String.valueOf(Config.POP3_PORT));
            props.put("mail.pop3.starttls.enable", "false");

            Session session = Session.getDefaultInstance(props);

            store = session.getStore("pop3");
            store.connect(Config.POP3_HOST, Config.USER, Config.PASS);

            inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);

            Message[] mensajes = inbox.getMessages();

            System.out.println("Mensajes encontrados: " + mensajes.length);

            for (Message mensaje : mensajes) {
                try {
                    String asunto = mensaje.getSubject();
                    String remitente = obtenerRemitente(mensaje);
                    String cuerpo = extraerCuerpo(mensaje);

                    System.out.println("--------------------------------");
                    System.out.println("De: " + remitente);
                    System.out.println("Asunto: " + asunto);
                    System.out.println("Cuerpo:");
                    System.out.println(cuerpo);

                    RespuestaComando respuesta = procesador.procesarRespuesta(
                            asunto,
                            cuerpo,
                            remitente
                    );
                    System.out.println("Respuesta generada:");
                    System.out.println(respuesta.texto());

                    boolean enviado = enviador.enviar(
                            remitente,
                            "Respuesta automatica",
                            respuesta
                    );

                    if (enviado) {
                        mensaje.setFlag(jakarta.mail.Flags.Flag.DELETED, true);
                    } else {
                        System.out.println("El correo se conserva porque la respuesta no pudo enviarse.");
                    }
                } catch (Exception e) {
                    System.out.println("Error procesando un correo. El mensaje se conserva:");
                    e.printStackTrace();
                }
            }

        } catch (Exception e) {
            System.out.println("Error leyendo correos:");
            e.printStackTrace();
        } finally {
            cerrarRecursos(inbox, store);
        }
    }

    private void cerrarRecursos(Folder inbox, Store store) {
        try {
            if (inbox != null && inbox.isOpen()) {
                inbox.close(true);
            }
        } catch (Exception e) {
            System.out.println("No se pudo cerrar la bandeja de entrada:");
            e.printStackTrace();
        }

        try {
            if (store != null && store.isConnected()) {
                store.close();
            }
        } catch (Exception e) {
            System.out.println("No se pudo cerrar la conexion POP3:");
            e.printStackTrace();
        }
    }

    private String obtenerRemitente(Message mensaje) throws Exception {
        if (mensaje.getFrom() == null || mensaje.getFrom().length == 0
                || !(mensaje.getFrom()[0] instanceof InternetAddress direccion)) {
            throw new IllegalArgumentException("El correo no tiene un remitente valido.");
        }

        return direccion.getAddress();
    }

    private String extraerCuerpo(Part parte) throws Exception {
        if (parte.isMimeType("text/plain")) {
            Object contenido = parte.getContent();
            return contenido == null ? "" : contenido.toString();
        }

        if (parte.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) parte.getContent();

            for (int i = 0; i < multipart.getCount(); i++) {
                Part subParte = multipart.getBodyPart(i);

                if (Part.ATTACHMENT.equalsIgnoreCase(subParte.getDisposition())) {
                    continue;
                }

                String texto = extraerCuerpo(subParte);
                if (!texto.isBlank()) {
                    return texto;
                }
            }
        }

        return "";
    }
}
