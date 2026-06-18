package bo.org.tecnoweb.correobot.validation;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ValidadorCliente {

    private static final Pattern TEXTO = Pattern.compile("[\\p{L} .'-]{2,100}");
    private static final Pattern CI = Pattern.compile("[A-Za-z0-9-]{3,30}");
    private static final Pattern CORREO = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    public String validarCrear(
            String nombre,
            String apellido,
            String ci,
            String genero,
            String fechaNacimiento,
            String email,
            String password,
            String rol
    ) {
        List<String> errores = new ArrayList<>();

        validarTexto(nombre, "nombre", errores);
        validarTexto(apellido, "apellido", errores);

        if (ci == null || ci.isBlank() || !CI.matcher(ci).matches()) {
            errores.add("ci debe tener entre 3 y 30 caracteres alfanumericos");
        }

        if (genero == null || genero.isBlank()) {
            errores.add("genero es obligatorio");
        } else if (genero.length() > 50) {
            errores.add("genero no puede superar 50 caracteres");
        }

        if (fechaNacimiento == null || fechaNacimiento.isBlank()) {
            errores.add("fecha_nacimiento es obligatoria");
        } else {
            try {
                LocalDate.parse(fechaNacimiento);
            } catch (DateTimeParseException e) {
                errores.add("fecha_nacimiento debe tener formato YYYY-MM-DD");
            }
        }

        if (email == null || email.isBlank() || !CORREO.matcher(email).matches()) {
            errores.add("email tiene formato invalido");
        }

        if (password == null || password.length() < 6) {
            errores.add("password debe tener al menos 6 caracteres");
        }

        if (rol == null || !rol.matches("administrador|veterinario|cliente")) {
            errores.add("rol debe ser administrador, veterinario o cliente");
        }

        return errores.isEmpty() ? null : String.join("\n- ", errores);
    }

    private void validarTexto(String valor, String campo, List<String> errores) {
        if (valor == null || valor.isBlank()) {
            errores.add(campo + " es obligatorio");
        } else if (!TEXTO.matcher(valor).matches()) {
            errores.add(campo + " contiene caracteres no permitidos");
        }
    }
}
