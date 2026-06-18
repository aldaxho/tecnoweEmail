package bo.org.tecnoweb.correobot.mail;

import java.util.Properties;

import bo.org.tecnoweb.correobot.command.RespuestaComando;
import bo.org.tecnoweb.correobot.config.Config;

import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;

public class EnviadorCorreo {

    private final PlantillaCorreoHtml plantillaCorreoHtml = new PlantillaCorreoHtml();

    public boolean enviar(String destino, String asunto, RespuestaComando respuesta) {
        try {
            Properties props = new Properties();

            props.put("mail.smtp.host", Config.SMTP_HOST);
            props.put("mail.smtp.port", String.valueOf(Config.SMTP_PORT));
           // probar sin autenticacion
            props.put("mail.smtp.auth", "false");
            props.put("mail.smtp.starttls.enable", "false");

            Session session = Session.getInstance(props, new jakarta.mail.Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(Config.EMAIL, Config.PASS);
                }
            });

            MimeMessage mensaje = new MimeMessage(session);
            mensaje.setFrom(new InternetAddress(Config.EMAIL));
            mensaje.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destino));
            mensaje.setSubject(asunto);

            MimeMultipart alternativas = crearAlternativas(respuesta);

            if (respuesta.tieneAdjunto()) {
                MimeBodyPart cuerpo = new MimeBodyPart();
                cuerpo.setContent(alternativas);

                MimeBodyPart adjunto = new MimeBodyPart();
                adjunto.setDataHandler(new jakarta.activation.DataHandler(
                        new ByteArrayDataSource(respuesta.adjunto(), respuesta.tipoAdjunto())
                ));
                adjunto.setFileName(respuesta.nombreAdjunto());

                MimeMultipart contenido = new MimeMultipart("mixed");
                contenido.addBodyPart(cuerpo);
                contenido.addBodyPart(adjunto);
                mensaje.setContent(contenido);
            } else {
                mensaje.setContent(alternativas);
            }

            Transport.send(mensaje);

            System.out.println("Respuesta enviada a: " + destino);
            return true;

        } catch (Exception e) {
            System.out.println("Error enviando correo:");
            e.printStackTrace();
            return false;
        }
    }

    private MimeMultipart crearAlternativas(RespuestaComando respuesta) throws Exception {
        MimeBodyPart textoPlano = new MimeBodyPart();
        textoPlano.setText(respuesta.texto(), "UTF-8");

        String html = respuesta.tieneHtml()
                ? respuesta.html()
                : plantillaCorreoHtml.crearRespuesta(respuesta.texto());

        MimeBodyPart textoHtml = new MimeBodyPart();
        textoHtml.setText(html, "UTF-8", "html");

        MimeMultipart alternativas = new MimeMultipart("alternative");
        alternativas.addBodyPart(textoPlano);
        alternativas.addBodyPart(textoHtml);
        return alternativas;
    }
}
