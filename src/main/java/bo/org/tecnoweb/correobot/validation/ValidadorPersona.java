package bo.org.tecnoweb.correobot.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class ValidadorPersona {

    private static final Pattern CI = Pattern.compile("[A-Za-z0-9-]{3,20}");
    private static final Pattern NOMBRE = Pattern.compile("[\\p{L} .'-]{2,100}");
    private static final Pattern TELEFONO = Pattern.compile("[0-9+() -]{5,30}");
    private static final Pattern CORREO = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );
    private static final Set<String> CAMPOS_PERMITIDOS = Set.of(
            "ci", "nombres", "apellidos", "tipo", "telefono", "celular", "correo"
    );

    public String validar(Map<String, String> datos) {
        List<String> errores = new ArrayList<>();

        validarObligatorio(datos, "ci", errores);
        validarObligatorio(datos, "nombres", errores);
        validarObligatorio(datos, "apellidos", errores);
        validarObligatorio(datos, "tipo", errores);

        agregarSiInvalido(datos, "ci", CI, "debe tener entre 3 y 20 caracteres alfanumericos", errores);
        agregarSiInvalido(datos, "nombres", NOMBRE, "contiene caracteres no permitidos", errores);
        agregarSiInvalido(datos, "apellidos", NOMBRE, "contiene caracteres no permitidos", errores);

        validarLongitud(datos, "tipo", 2, 50, errores);
        validarOpcional(datos, "telefono", TELEFONO, "tiene formato invalido", errores);
        validarOpcional(datos, "celular", TELEFONO, "tiene formato invalido", errores);
        validarOpcional(datos, "correo", CORREO, "tiene formato invalido", errores);

        for (String campo : datos.keySet()) {
            if (!CAMPOS_PERMITIDOS.contains(campo)) {
                errores.add("campo desconocido: " + campo);
            }
        }

        return errores.isEmpty() ? null : String.join("\n- ", errores);
    }

    public String validarCi(String ci) {
        if (ci == null || ci.isBlank()) {
            return "el campo ci es obligatorio.";
        }

        if (!CI.matcher(ci).matches()) {
            return "el ci debe tener entre 3 y 20 caracteres alfanumericos.";
        }

        return null;
    }

    private void validarObligatorio(Map<String, String> datos, String campo, List<String> errores) {
        String valor = datos.get(campo);
        if (valor == null || valor.isBlank()) {
            errores.add("el campo " + campo + " es obligatorio");
        }
    }

    private void agregarSiInvalido(
            Map<String, String> datos,
            String campo,
            Pattern patron,
            String mensaje,
            List<String> errores
    ) {
        String valor = datos.get(campo);
        if (valor != null && !valor.isBlank() && !patron.matcher(valor).matches()) {
            errores.add(campo + " " + mensaje);
        }
    }

    private void validarOpcional(
            Map<String, String> datos,
            String campo,
            Pattern patron,
            String mensaje,
            List<String> errores
    ) {
        agregarSiInvalido(datos, campo, patron, mensaje, errores);
    }

    private void validarLongitud(
            Map<String, String> datos,
            String campo,
            int minimo,
            int maximo,
            List<String> errores
    ) {
        String valor = datos.get(campo);
        if (valor != null && !valor.isBlank()
                && (valor.length() < minimo || valor.length() > maximo)) {
            errores.add(campo + " debe tener entre " + minimo + " y " + maximo + " caracteres");
        }
    }
}
