package bo.org.tecnoweb.correobot.command;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import bo.org.tecnoweb.correobot.dao.ClienteDAO;
import bo.org.tecnoweb.correobot.dao.PermisoDAO;
import bo.org.tecnoweb.correobot.dao.PersonaDAO;
import bo.org.tecnoweb.correobot.dao.VeterinariaDAO;
import bo.org.tecnoweb.correobot.mail.EnviadorCorreo;
import bo.org.tecnoweb.correobot.mail.PlantillaCorreoHtml;
import bo.org.tecnoweb.correobot.pagos.PagoFacilClient;
import bo.org.tecnoweb.correobot.pagos.ResultadoPagoFacil;
import bo.org.tecnoweb.correobot.validation.ValidadorCliente;
import bo.org.tecnoweb.correobot.validation.ValidadorPersona;

public class ProcesadorComandos {

    private static final BigDecimal MONTO_QR_MINIMO = new BigDecimal("0.01");
    private static final BigDecimal MONTO_QR_MAXIMO = new BigDecimal("0.50");

    private final ClienteDAO clienteDAO = new ClienteDAO();
    private final VeterinariaDAO veterinariaDAO = new VeterinariaDAO();
    private final ValidadorCliente validadorCliente = new ValidadorCliente();
    private final PersonaDAO personaDAO = new PersonaDAO();
    private final ValidadorPersona validadorPersona = new ValidadorPersona();
    private final PagoFacilClient pagoFacilClient = new PagoFacilClient();
    private final PlantillaCorreoHtml plantillaCorreoHtml = new PlantillaCorreoHtml();
    private final PermisoDAO permisoDAO = new PermisoDAO();
    private final EnviadorCorreo enviadorCorreo = new EnviadorCorreo();

    public String procesar(String asunto) {
        return procesar(asunto, "");
    }

    public String procesar(String asunto, String cuerpo) {
        return procesarRespuesta(asunto, cuerpo, "").texto();
    }

    public RespuestaComando procesarRespuesta(String asunto, String cuerpo) {
        return procesarRespuesta(asunto, cuerpo, "");
    }

    public RespuestaComando procesarRespuesta(
            String asunto,
            String cuerpo,
            String correoRemitente
    ) {
        if (asunto == null || asunto.trim().isEmpty()) {
            return RespuestaComando.soloTexto("Error: no se recibio ningun comando.");
        }

        asunto = limpiarAsunto(asunto);
        String comando = normalizarComando(asunto);
        String respuesta;

        if (comando.equals("AYUDA") || comando.equals("HELP")) {
            String rol = permisoDAO.obtenerRol(correoRemitente);
            Set<String> permisos = permisoDAO.listarPermisos(correoRemitente);
            respuesta = ayuda(rol, permisos);
            return RespuestaComando.conHtml(
                    respuesta,
                    plantillaCorreoHtml.crearAyuda(rol, permisos)
            );
        }

        String permiso = permisoParaComando(comando);
        if (!puedeEjecutar(correoRemitente, comando, permiso)) {
            return RespuestaComando.soloTexto("""
                    Error: no tiene permiso para ejecutar este comando.

                    Correo: %s
                    Comando: %s
                    Permiso requerido: %s

                    Si aun no esta registrado, use CREATECLIENTES desde su propio correo.
                    """.formatted(correoRemitente, asunto, permiso));
        }

        if (comando.startsWith("LISTARCLIENTES")) {
            return RespuestaComando.soloTexto(procesarListarClientes(asunto));
        }

        if (comando.startsWith("CREATECLIENTES")) {
            return RespuestaComando.soloTexto(procesarCreateClientes(asunto, correoRemitente));
        }

        String respuestaDocumentada = procesarComandoDocumentado(comando, asunto, correoRemitente);
        if (respuestaDocumentada != null) {
            return RespuestaComando.soloTexto(respuestaDocumentada);
        }

        if (comando.equals("INSERT")) {
            respuesta = procesarInsert(cuerpo);
            return RespuestaComando.soloTexto(respuesta);
        }

        if (comando.equals("SEARCH")) {
            respuesta = procesarSearch(cuerpo);
            return RespuestaComando.soloTexto(respuesta);
        }

        if (comando.equals("UPDATE")) {
            respuesta = procesarUpdate(cuerpo);
            return RespuestaComando.soloTexto(respuesta);
        }

        if (comando.equals("DELETE")) {
            respuesta = procesarDelete(cuerpo);
            return RespuestaComando.soloTexto(respuesta);
        }

        if (comando.equals("LIST")) {
            return RespuestaComando.soloTexto(personaDAO.listarPersonas());
        }

        if (comando.equals("GENERAR_QR")) {
            return procesarGenerarQr(cuerpo, correoRemitente);
        }

        if (comando.equals("CONSULTAR_QR")) {
            return procesarConsultarQr(cuerpo);
        }

        if (comando.startsWith("LISPER")) {
            return RespuestaComando.soloTexto(procesarLisPer(asunto));
        }

        if (comando.startsWith("INSPER")) {
            return RespuestaComando.soloTexto(procesarInsPer(asunto));
        }

        if (comando.startsWith("BUSPER") || comando.startsWith("CONPER")) {
            return RespuestaComando.soloTexto(procesarBusPer(asunto));
        }

        if (comando.startsWith("MODPER") || comando.startsWith("ACTPER")) {
            return RespuestaComando.soloTexto(procesarModPer(asunto));
        }

        if (comando.startsWith("ELIPER") || comando.startsWith("DELPER")) {
            return RespuestaComando.soloTexto(procesarEliPer(asunto));
        }

        return RespuestaComando.soloTexto(
                "Error: comando no reconocido.\nComando recibido: " + asunto
        );
    }

    private String procesarInsert(String cuerpo) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        String error = validarDatosPersona(resultado);

        if (error != null) {
            return "Error en INSERT: " + error;
        }

        Map<String, String> datos = resultado.datos();
        return personaDAO.insertarPersona(
                datos.get("ci"),
                datos.get("nombres"),
                datos.get("apellidos"),
                datos.get("tipo"),
                datos.getOrDefault("telefono", ""),
                datos.getOrDefault("celular", ""),
                datos.getOrDefault("correo", "")
        );
    }

    private String procesarSearch(String cuerpo) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        String error = validarSoloCi(resultado);

        if (error != null) {
            return "Error en SEARCH: " + error;
        }

        Map<String, String> datos = resultado.datos();
        return personaDAO.buscarPersona(datos.get("ci"));
    }

    private String procesarUpdate(String cuerpo) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        String error = validarDatosPersona(resultado);

        if (error != null) {
            return "Error en UPDATE: " + error;
        }

        Map<String, String> datos = resultado.datos();
        return personaDAO.actualizarPersona(
                datos.get("ci"),
                datos.get("nombres"),
                datos.get("apellidos"),
                datos.get("tipo"),
                datos.getOrDefault("telefono", ""),
                datos.getOrDefault("celular", ""),
                datos.getOrDefault("correo", "")
        );
    }

    private String procesarDelete(String cuerpo) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        String error = validarSoloCi(resultado);

        if (error != null) {
            return "Error en DELETE: " + error;
        }

        Map<String, String> datos = resultado.datos();
        return personaDAO.eliminarPersona(datos.get("ci"));
    }

    private String procesarListarClientes(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 1 || !parametros.get(0).equals("*")) {
            return """
                    Error en LISTARCLIENTES: se esperaba el parametro "*".

                    Formato correcto:
                    LISTARCLIENTES[*]
                    """;
        }

        return clienteDAO.listarClientes();
    }

    private String procesarCreateClientes(String asunto, String correoRemitente) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 6 && parametros.size() != 7) {
            return """
                    Error en CREATECLIENTES: se esperaban 6 o 7 parametros.

                    Formato correcto:
                    CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email]
                    CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email, rol]

                    Ejemplo:
                    CREATECLIENTES[Gonzalo, Quispe Huanca, 12345678, masculino, 2000-11-01, ruddygonzqh@gmail.com]
                    """;
        }

        String nombre = parametros.get(0);
        String apellido = parametros.get(1);
        String ci = parametros.get(2);
        String genero = parametros.get(3);
        String fechaNacimiento = parametros.get(4);
        String email = parametros.get(5);
        String rolSolicitado = parametros.size() == 7
                ? parametros.get(6).trim().toLowerCase(Locale.ROOT)
                : "cliente";
        String rol = clienteDAO.esAdministrador(correoRemitente) ? rolSolicitado : "cliente";
        String password = generarPassword(nombre, ci, rol);

        String error = validadorCliente.validarCrear(
                nombre,
                apellido,
                ci,
                genero,
                fechaNacimiento,
                email,
                password,
                rol
        );

        if (error != null) {
            return "Error en CREATECLIENTES:\n- " + error;
        }

        String resultado = clienteDAO.crearCliente(
                nombre,
                apellido,
                ci,
                genero,
                fechaNacimiento,
                email,
                password,
                rol
        );

        if (resultado.startsWith("Exito")) {
            enviarBienvenida(nombre, apellido, email, rol, password);
        }

        return resultado;
    }

    private String procesarComandoDocumentado(String comando, String asunto, String correoRemitente) {
        if (comando.startsWith("LISTARMASCOTAS")) {
            return validarAsterisco(asunto, "LISTARMASCOTAS")
                    ? veterinariaDAO.listarMascotas(correoRemitente, esCliente(correoRemitente))
                    : errorAsterisco("LISTARMASCOTAS");
        }
        if (comando.startsWith("CREATEMASCOTAS")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 7) {
                return """
                        Error en CREATEMASCOTAS: se esperaban 7 parametros.
                        Formato: CREATEMASCOTAS[nombre,peso,color,fecha_nacimiento,url_foto,cliente_id,raza_id]
                        """;
            }
            return veterinariaDAO.crearMascota(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4), p.get(5), p.get(6));
        }
        if (comando.startsWith("CREATEESPECIES")) {
            List<String> p = extraerParametros(asunto);
            return p.size() == 1
                    ? veterinariaDAO.crearEspecie(p.get(0))
                    : "Error en CREATEESPECIES: Formato correcto CREATEESPECIES[nombre]";
        }
        if (comando.startsWith("CREATERAZAS")) {
            List<String> p = extraerParametros(asunto);
            return p.size() == 2
                    ? veterinariaDAO.crearRaza(p.get(0), p.get(1))
                    : "Error en CREATERAZAS: Formato correcto CREATERAZAS[nombre, especie_id]";
        }
        if (comando.startsWith("LISTARMEDICAMENTOS")) {
            return validarAsterisco(asunto, "LISTARMEDICAMENTOS")
                    ? veterinariaDAO.listarMedicamentos()
                    : errorAsterisco("LISTARMEDICAMENTOS");
        }
        if (comando.startsWith("CREATECATEGORIAS")) {
            List<String> p = extraerParametros(asunto);
            return p.size() == 1
                    ? veterinariaDAO.crearCategoria(p.get(0))
                    : "Error en CREATECATEGORIAS: Formato correcto CREATECATEGORIAS[nombre]";
        }
        if (comando.startsWith("CREATEMEDICAMENTOS")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 6) {
                return """
                        Error en CREATEMEDICAMENTOS: se esperaban 6 parametros.
                        Formato: CREATEMEDICAMENTOS[nombre,dosificacion,fabricante,fecha_vencimiento,sustancia_controlada,categoria_id]
                        """;
            }
            return veterinariaDAO.crearMedicamento(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4), p.get(5));
        }
        if (comando.startsWith("LISTARINVENTARIOS")) {
            return validarAsterisco(asunto, "LISTARINVENTARIOS")
                    ? veterinariaDAO.listarInventarios()
                    : errorAsterisco("LISTARINVENTARIOS");
        }
        if (comando.startsWith("CREATEALMACENES")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 3) {
                return "Error en CREATEALMACENES: Formato correcto CREATEALMACENES[nombre,ubicacion,descripcion]";
            }
            return veterinariaDAO.crearAlmacen(p.get(0), p.get(1), p.get(2));
        }
        if (comando.startsWith("CREATEPROVEEDORES")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 5) {
                return "Error en CREATEPROVEEDORES: Formato correcto CREATEPROVEEDORES[nombre,pais,telefono,email,direccion]";
            }
            return veterinariaDAO.crearProveedor(p.get(0), p.get(1), p.get(2), p.get(3), p.get(4));
        }
        if (comando.startsWith("CREATEINVENTARIOS")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 4) {
                return "Error en CREATEINVENTARIOS: Formato correcto CREATEINVENTARIOS[producto_id,almacen_id,stock,precio]";
            }
            return veterinariaDAO.crearInventario(p.get(0), p.get(1), p.get(2), p.get(3));
        }
        if (comando.startsWith("LISTARNOTASVENTAS")) {
            return validarAsterisco(asunto, "LISTARNOTASVENTAS")
                    ? veterinariaDAO.listarNotasVentas(correoRemitente, esCliente(correoRemitente))
                    : errorAsterisco("LISTARNOTASVENTAS");
        }
        if (comando.startsWith("CREATENOTASVENTAS")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 4) {
                return """
                        Error en CREATENOTASVENTAS: se esperaban 4 parametros.
                        Formato: CREATENOTASVENTAS[cliente_id,usuario_id,consulta_id,monto_total]
                        Use consulta_id vacio si no aplica.
                        """;
            }
            return veterinariaDAO.crearNotaVenta(p.get(0), p.get(1), p.get(2), p.get(3));
        }
        if (comando.startsWith("LISTARNOTASCOMPRAS")) {
            return validarAsterisco(asunto, "LISTARNOTASCOMPRAS")
                    ? veterinariaDAO.listarNotasCompras()
                    : errorAsterisco("LISTARNOTASCOMPRAS");
        }
        if (comando.startsWith("CREATENOTASCOMPRAS")) {
            List<String> p = extraerParametros(asunto);
            if (p.size() != 4) {
                return """
                        Error en CREATENOTASCOMPRAS: se esperaban 4 parametros.
                        Formato: CREATENOTASCOMPRAS[proveedor_id,almacen_id,usuario_id,monto_total]
                        """;
            }
            return veterinariaDAO.crearNotaCompra(p.get(0), p.get(1), p.get(2), p.get(3));
        }
        if (comando.startsWith("LISTARCOMPRASPORMES")) {
            return validarAsterisco(asunto, "LISTARCOMPRASPORMES")
                    ? veterinariaDAO.listarComprasPorMes()
                    : errorAsterisco("LISTARCOMPRASPORMES");
        }
        if (comando.startsWith("LISTARCOMPRASPORPROVEEDOR")) {
            return validarAsterisco(asunto, "LISTARCOMPRASPORPROVEEDOR")
                    ? veterinariaDAO.listarComprasPorProveedor()
                    : errorAsterisco("LISTARCOMPRASPORPROVEEDOR");
        }
        if (comando.startsWith("LISTARVENTASPORCLIENTE")) {
            return validarAsterisco(asunto, "LISTARVENTASPORCLIENTE")
                    ? veterinariaDAO.listarVentasPorCliente()
                    : errorAsterisco("LISTARVENTASPORCLIENTE");
        }
        if (comando.startsWith("LISTARVENTASPORMES")) {
            return validarAsterisco(asunto, "LISTARVENTASPORMES")
                    ? veterinariaDAO.listarVentasPorMes()
                    : errorAsterisco("LISTARVENTASPORMES");
        }
        return null;
    }

    private boolean validarAsterisco(String asunto, String comando) {
        List<String> parametros = extraerParametros(asunto);
        return parametros.size() == 1 && parametros.get(0).equals("*");
    }

    private String errorAsterisco(String comando) {
        return "Error en " + comando + ": Formato correcto " + comando + "[*]";
    }

    private RespuestaComando procesarGenerarQr(String cuerpo, String correoRemitente) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        Map<String, String> datos = resultado.datos();
        List<String> errores = new ArrayList<>(resultado.errores());

        String ci = datos.get("ci");
        String nombre = datos.get("nombre");
        String telefono = datos.get("telefono");
        String montoTexto = datos.get("monto");
        String concepto = datos.get("concepto");
        String notaVentaId = datos.get("nota_venta_id");

        String errorCi = validadorPersona.validarCi(ci);
        if (errorCi != null) {
            errores.add(errorCi);
        }

        if (nombre == null || nombre.isBlank()) {
            errores.add("el campo nombre es obligatorio.");
        } else if (nombre.length() > 100) {
            errores.add("nombre no puede superar 100 caracteres.");
        }

        if (telefono == null || !telefono.matches("[0-9+() -]{5,30}")) {
            errores.add("telefono es obligatorio y debe tener un formato valido.");
        }

        if (correoRemitente == null || correoRemitente.isBlank()) {
            errores.add("no se pudo obtener el correo del remitente.");
        }

        BigDecimal monto = null;
        if (montoTexto == null || montoTexto.isBlank()) {
            errores.add("el campo monto es obligatorio.");
        } else {
            try {
                String montoNormalizado = montoTexto.trim().replace(',', '.');

                if (!montoNormalizado.matches("\\d+(\\.\\d{1,2})?")) {
                    errores.add("monto debe tener formato decimal con maximo 2 decimales.");
                } else {
                    monto = new BigDecimal(montoNormalizado);
                    if (monto.compareTo(MONTO_QR_MINIMO) < 0
                            || monto.compareTo(MONTO_QR_MAXIMO) > 0) {
                        errores.add("monto debe estar entre 0.01 y 0.50 BOB.");
                    }
                }
            } catch (NumberFormatException e) {
                errores.add("monto debe ser un numero valido.");
            }
        }

        if (concepto == null || concepto.isBlank()) {
            errores.add("el campo concepto es obligatorio.");
        } else if (concepto.length() > 200) {
            errores.add("concepto no puede superar 200 caracteres.");
        }

        for (String campo : datos.keySet()) {
            if (!campo.equals("ci")
                    && !campo.equals("nombre")
                    && !campo.equals("telefono")
                    && !campo.equals("monto")
                    && !campo.equals("concepto")
                    && !campo.equals("nota_venta_id")) {
                errores.add("campo desconocido: " + campo);
            }
        }

        if (notaVentaId != null && !notaVentaId.isBlank() && !notaVentaId.matches("\\d+")) {
            errores.add("nota_venta_id debe ser numerico.");
        }

        if (!errores.isEmpty()) {
            return RespuestaComando.soloTexto(
                    "Error en GENERAR_QR:\n- " + String.join("\n- ", errores)
            );
        }

        ResultadoPagoFacil resultadoPago = pagoFacilClient.generarQr(
                ci,
                nombre,
                telefono,
                correoRemitente,
                monto.toPlainString(),
                concepto
        );

        if (!resultadoPago.exitoso()) {
            return RespuestaComando.soloTexto(
                    "Error al generar el QR con PagoFacil:\n" + resultadoPago.mensaje()
            );
        }

        String texto = """
                QR de PagoFacil generado correctamente.

                Transaccion: %s
                Nota de venta: %s
                Cliente: %s
                CI: %s
                Monto: %s BOB
                Concepto: %s
                Estado inicial: %s

                Guarde el ID de transaccion para consultar el estado del pago.
        """.formatted(
                resultadoPago.transaccionId(),
                notaVentaId == null || notaVentaId.isBlank() ? "No asociada" : notaVentaId,
                nombre,
                ci,
                monto.toPlainString(),
                concepto,
                resultadoPago.estado()
        );

        if (notaVentaId != null && !notaVentaId.isBlank()) {
            String registroPago = veterinariaDAO.registrarPagoQrPendiente(
                    monto.toPlainString(),
                    resultadoPago.transaccionId(),
                    notaVentaId
            );
            texto += "\n" + registroPago + "\n";
        }

        return RespuestaComando.conAdjunto(
                texto,
                resultadoPago.qrPng(),
                "qr-pagofacil-" + resultadoPago.transaccionId() + ".png",
                "image/png"
        );
    }

    private RespuestaComando procesarConsultarQr(String cuerpo) {
        DatosCuerpo resultado = extraerDatosCuerpo(cuerpo);
        List<String> errores = new ArrayList<>(resultado.errores());
        String transaccion = resultado.datos().get("transaccion");

        if (transaccion == null || !transaccion.matches("\\d+")) {
            errores.add("transaccion es obligatoria y debe ser el ID numerico de PagoFacil.");
        }

        for (String campo : resultado.datos().keySet()) {
            if (!campo.equals("transaccion")) {
                errores.add("campo desconocido: " + campo);
            }
        }

        if (!errores.isEmpty()) {
            return RespuestaComando.soloTexto(
                    "Error en CONSULTAR_QR:\n- " + String.join("\n- ", errores)
            );
        }

        ResultadoPagoFacil consulta = pagoFacilClient.consultarEstado(transaccion);
        if (!consulta.exitoso()) {
            return RespuestaComando.soloTexto(
                    "Error consultando el QR:\n" + consulta.mensaje()
            );
        }

        return RespuestaComando.soloTexto("""
                Estado de transaccion PagoFacil

                Transaccion: %s
                Estado: %s
                Mensaje: %s
                """.formatted(
                consulta.transaccionId(),
                consulta.estado(),
                consulta.mensaje()
        ));
    }

    private String procesarLisPer(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 1) {
            return "Error en LISPER: se esperaba 1 parametro. Ejemplo: LISPER[\"*\"]";
        }

        String filtro = parametros.get(0);

        if (!filtro.equals("*")) {
            return "Error en LISPER: por ahora solo se acepta LISPER[\"*\"]";
        }

        return personaDAO.listarPersonas();
    }

    private String procesarInsPer(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 7) {
            return """
                    Error en INSPER: se esperaban 7 parametros.

                    Formato correcto:
                    INSPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                    """;
        }

        Map<String, String> datos = new LinkedHashMap<>();
        datos.put("ci", parametros.get(0));
        datos.put("nombres", parametros.get(1));
        datos.put("apellidos", parametros.get(2));
        datos.put("tipo", parametros.get(3));
        datos.put("telefono", parametros.get(4));
        datos.put("celular", parametros.get(5));
        datos.put("correo", parametros.get(6));

        String error = validadorPersona.validar(datos);
        if (error != null) {
            return "Error en INSPER:\n- " + error;
        }

        return personaDAO.insertarPersona(
                datos.get("ci"),
                datos.get("nombres"),
                datos.get("apellidos"),
                datos.get("tipo"),
                datos.get("telefono"),
                datos.get("celular"),
                datos.get("correo")
        );
    }

    private String procesarBusPer(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 1) {
            return """
                    Error en BUSPER: se esperaba 1 parametro.

                    Formato correcto:
                    BUSPER["ci"]
                    """;
        }

        String ci = parametros.get(0);
        String error = validadorPersona.validarCi(ci);
        if (error != null) {
            return "Error en BUSPER:\n- " + error;
        }

        return personaDAO.buscarPersona(ci);
    }

    private String procesarModPer(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 7) {
            return """
                    Error en MODPER: se esperaban 7 parametros.

                    Formato correcto:
                    MODPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                    """;
        }

        Map<String, String> datos = crearDatosPersona(parametros);
        String error = validadorPersona.validar(datos);
        if (error != null) {
            return "Error en MODPER:\n- " + error;
        }

        return personaDAO.actualizarPersona(
                datos.get("ci"),
                datos.get("nombres"),
                datos.get("apellidos"),
                datos.get("tipo"),
                datos.get("telefono"),
                datos.get("celular"),
                datos.get("correo")
        );
    }

    private String procesarEliPer(String asunto) {
        List<String> parametros = extraerParametros(asunto);

        if (parametros.size() != 1) {
            return """
                    Error en ELIPER: se esperaba 1 parametro.

                    Formato correcto:
                    ELIPER["ci"]
                    """;
        }

        String ci = parametros.get(0);
        String error = validadorPersona.validarCi(ci);
        if (error != null) {
            return "Error en ELIPER:\n- " + error;
        }

        return personaDAO.eliminarPersona(ci);
    }

    private Map<String, String> crearDatosPersona(List<String> parametros) {
        Map<String, String> datos = new LinkedHashMap<>();
        datos.put("ci", parametros.get(0));
        datos.put("nombres", parametros.get(1));
        datos.put("apellidos", parametros.get(2));
        datos.put("tipo", parametros.get(3));
        datos.put("telefono", parametros.get(4));
        datos.put("celular", parametros.get(5));
        datos.put("correo", parametros.get(6));
        return datos;
    }

    private DatosCuerpo extraerDatosCuerpo(String cuerpo) {
        Map<String, String> datos = new LinkedHashMap<>();
        List<String> errores = new ArrayList<>();

        if (cuerpo == null || cuerpo.isBlank()) {
            return new DatosCuerpo(datos, errores);
        }

        for (String linea : cuerpo.split("\\R")) {
            String lineaLimpia = linea.trim();

            if (lineaLimpia.isEmpty()) {
                continue;
            }

            int separador = lineaLimpia.indexOf(':');
            if (separador <= 0) {
                continue;
            }

            String clave = normalizarClave(lineaLimpia.substring(0, separador));
            String valor = lineaLimpia.substring(separador + 1).trim();

            if (!clave.isEmpty()) {
                if (datos.containsKey(clave)) {
                    errores.add("el campo " + clave + " esta repetido.");
                }
                datos.put(clave, valor);
            }
        }

        return new DatosCuerpo(datos, errores);
    }

    private String validarDatosPersona(DatosCuerpo resultado) {
        List<String> errores = new ArrayList<>(resultado.errores());
        String errorPersona = validadorPersona.validar(resultado.datos());
        if (errorPersona != null) {
            errores.add(errorPersona);
        }

        if (errores.isEmpty()) {
            return null;
        }

        return "\n- " + String.join("\n- ", errores);
    }

    private String validarSoloCi(DatosCuerpo resultado) {
        List<String> errores = new ArrayList<>(resultado.errores());
        String errorCi = validadorPersona.validarCi(resultado.datos().get("ci"));
        if (errorCi != null) {
            errores.add(errorCi);
        }

        for (String campo : resultado.datos().keySet()) {
            if (!campo.equals("ci")) {
                errores.add("campo desconocido: " + campo);
            }
        }

        return errores.isEmpty() ? null : "\n- " + String.join("\n- ", errores);
    }

    private List<String> extraerParametros(String asunto) {
        List<String> parametros = new ArrayList<>();

        int inicio = asunto.indexOf("[");
        int fin = asunto.lastIndexOf("]");

        if (inicio == -1 || fin == -1 || fin <= inicio) {
            return parametros;
        }

        String contenido = asunto.substring(inicio + 1, fin).trim();

        boolean dentroComillas = false;
        StringBuilder actual = new StringBuilder();

        for (int i = 0; i < contenido.length(); i++) {
            char c = contenido.charAt(i);

            if (c == '"') {
                dentroComillas = !dentroComillas;
                continue;
            }

            if (c == ',' && !dentroComillas) {
                parametros.add(actual.toString().trim());
                actual.setLength(0);
            } else {
                actual.append(c);
            }
        }

        if (actual.length() > 0) {
            parametros.add(actual.toString().trim());
        }

        return parametros;
    }

    private String limpiarAsunto(String asunto) {
        asunto = asunto.trim();

        boolean teniaPrefijo;
        do {
            teniaPrefijo = false;
            String mayusculas = asunto.toUpperCase(Locale.ROOT);

            if (mayusculas.startsWith("FWD:")) {
                asunto = asunto.substring(4).trim();
                teniaPrefijo = true;
            } else if (mayusculas.startsWith("FW:") || mayusculas.startsWith("RE:")) {
                asunto = asunto.substring(3).trim();
                teniaPrefijo = true;
            }
        } while (teniaPrefijo);

        return asunto;
    }

    private String normalizarComando(String asunto) {
        String normalizado = Normalizer.normalize(asunto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalizado.toUpperCase(Locale.ROOT);
    }

    private String normalizarClave(String clave) {
        String normalizada = Normalizer.normalize(clave, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalizada.trim().toLowerCase(Locale.ROOT);
    }

    private String ayuda(String rol, Set<String> permisos) {
        StringBuilder ayuda = new StringBuilder();
        ayuda.append("GUIA RAPIDA DE COMANDOS\n\n");

        if (rol == null) {
            ayuda.append("""
                    Su correo aun no esta registrado.

                    Puede crear una cuenta de cliente enviando:
                    CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email]

                    Si necesita rol veterinario o administrador, debe solicitar que un administrador lo cree.
                    """);
            return ayuda.toString();
        }

        ayuda.append("Rol detectado: ").append(rol).append("\n\n");
        agregarAyudaSi(ayuda, "administrador".equalsIgnoreCase(rol), "Registro",
                """
                CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email]
                CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email, rol]
                """);
        agregarAyudaSi(ayuda, permisos.contains("listar_clientes"), "Clientes", """
                LISTARCLIENTES[*]
                """);
        agregarAyudaSi(ayuda,
                permisos.contains("gestionar_mascotas") || permisos.contains("listar_mascotas"),
                "Mascotas",
                comandosPorPermiso(permisos, "gestionar_mascotas", """
                        CREATEESPECIES[nombre]
                        CREATERAZAS[nombre,especie_id]
                        CREATEMASCOTAS[nombre,peso,color,fecha_nacimiento,url_foto,cliente_id,raza_id]
                        """)
                        + comandosPorPermiso(permisos, "listar_mascotas", "LISTARMASCOTAS[*]\n"));
        agregarAyudaSi(ayuda,
                !"cliente".equalsIgnoreCase(rol)
                        && (permisos.contains("gestionar_productos") || permisos.contains("listar_productos")),
                "Productos",
                comandosPorPermiso(permisos, "gestionar_productos", """
                        CREATECATEGORIAS[nombre]
                        CREATEMEDICAMENTOS[nombre,dosificacion,fabricante,fecha_vencimiento,sustancia_controlada,categoria_id]
                        """)
                        + comandosPorPermiso(permisos, "listar_productos", "LISTARMEDICAMENTOS[*]\n"));
        agregarAyudaSi(ayuda,
                permisos.contains("gestionar_inventarios") || permisos.contains("listar_inventarios"),
                "Inventario",
                comandosPorPermiso(permisos, "gestionar_inventarios", """
                        CREATEALMACENES[nombre,ubicacion,descripcion]
                        CREATEPROVEEDORES[nombre,pais,telefono,email,direccion]
                        CREATEINVENTARIOS[producto_id,almacen_id,stock,precio]
                        """)
                        + comandosPorPermiso(permisos, "listar_inventarios", "LISTARINVENTARIOS[*]\n"));
        agregarAyudaSi(ayuda,
                permisos.contains("gestionar_ventas") || permisos.contains("listar_ventas"),
                "Ventas",
                comandosPorPermiso(permisos, "gestionar_ventas", "CREATENOTASVENTAS[cliente_id,usuario_id,consulta_id,monto_total]\n")
                        + comandosPorPermiso(permisos, "listar_ventas", "LISTARNOTASVENTAS[*]\n"));
        agregarAyudaSi(ayuda,
                permisos.contains("gestionar_compras") || permisos.contains("listar_compras"),
                "Compras",
                comandosPorPermiso(permisos, "gestionar_compras", "CREATENOTASCOMPRAS[proveedor_id,almacen_id,usuario_id,monto_total]\n")
                        + comandosPorPermiso(permisos, "listar_compras", "LISTARNOTASCOMPRAS[*]\n"));
        agregarAyudaSi(ayuda, permisos.contains("gestionar_pagos"), "Pagos QR", """
                GENERAR_QR con cuerpo: ci, nota_venta_id, nombre, telefono, monto, concepto
                CONSULTAR_QR con cuerpo: transaccion
                """);
        agregarAyudaSi(ayuda, permisos.contains("ver_reportes"), "Reportes", """
                LISTARCOMPRASPORMES[*]
                LISTARCOMPRASPORPROVEEDOR[*]
                LISTARVENTASPORCLIENTE[*]
                LISTARVENTASPORMES[*]
                """);
        agregarAyudaSi(ayuda, permisos.contains("administrar_sistema"), "Compatibilidad tecnica", """
                LISPER["*"]
                INSPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                BUSPER["ci"]
                MODPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                ELIPER["ci"]
                """);

        return ayuda.toString();
    }

    private void agregarAyudaSi(StringBuilder ayuda, boolean condicion, String titulo, String comandos) {
        if (!condicion || comandos == null || comandos.isBlank()) {
            return;
        }

        ayuda.append(titulo).append(":\n");
        ayuda.append(comandos.strip()).append("\n\n");
    }

    private String comandosPorPermiso(Set<String> permisos, String permiso, String comandos) {
        return permisos.contains(permiso) ? comandos : "";
    }

    private boolean puedeEjecutar(String correoRemitente, String comando, String permiso) {
        if (comando.startsWith("CREATECLIENTES")) {
            String rol = permisoDAO.obtenerRol(correoRemitente);
            return rol == null || "administrador".equalsIgnoreCase(rol);
        }

        if (esCliente(correoRemitente) && comando.startsWith("LISTARMEDICAMENTOS")) {
            return false;
        }
        return permisoDAO.tienePermiso(correoRemitente, permiso);
    }

    private boolean esCliente(String correoRemitente) {
        String rol = permisoDAO.obtenerRol(correoRemitente);
        return "cliente".equalsIgnoreCase(rol);
    }

    private String generarPassword(String nombre, String ci, String rol) {
        String base = nombre == null || nombre.isBlank()
                ? "usuario"
                : nombre.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");

        if (base.length() > 8) {
            base = base.substring(0, 8);
        }

        String ultimosCi = ci == null ? "0000" : ci.replaceAll("[^0-9]", "");
        if (ultimosCi.length() > 4) {
            ultimosCi = ultimosCi.substring(ultimosCi.length() - 4);
        }
        if (ultimosCi.isBlank()) {
            ultimosCi = "2026";
        }

        return base + ultimosCi + "!";
    }

    private void enviarBienvenida(
            String nombre,
            String apellido,
            String email,
            String rol,
            String password
    ) {
        String texto = """
                Bienvenido(a) a Clinica Veterinaria Fumican.

                Su cuenta fue creada correctamente.

                Nombre: %s %s
                Correo: %s
                Rol: %s
                Password temporal: %s

                Puede enviar HELP al correo del sistema para ver los comandos disponibles.
                """.formatted(nombre, apellido, email, rol, password);

        enviadorCorreo.enviar(
                email,
                "Cuenta creada - CorreoBot Fumican",
                RespuestaComando.soloTexto(texto)
        );
    }

    private String permisoParaComando(String comando) {
        if (comando.startsWith("LISTARCLIENTES")) {
            return "listar_clientes";
        }
        if (comando.startsWith("CREATECLIENTES")) {
            return "crear_clientes";
        }
        if (comando.startsWith("LISTARMASCOTAS")
                || comando.startsWith("CREATEMASCOTAS")
                || comando.startsWith("CREATEESPECIES")
                || comando.startsWith("CREATERAZAS")) {
            return comando.startsWith("LISTAR") ? "listar_mascotas" : "gestionar_mascotas";
        }
        if (comando.startsWith("LISTARMEDICAMENTOS")
                || comando.startsWith("CREATEMEDICAMENTOS")
                || comando.startsWith("CREATECATEGORIAS")) {
            return comando.startsWith("LISTAR") ? "listar_productos" : "gestionar_productos";
        }
        if (comando.startsWith("LISTARINVENTARIOS")
                || comando.startsWith("CREATEINVENTARIOS")
                || comando.startsWith("CREATEALMACENES")
                || comando.startsWith("CREATEPROVEEDORES")) {
            return comando.startsWith("LISTAR") ? "listar_inventarios" : "gestionar_inventarios";
        }
        if (comando.startsWith("LISTARNOTASVENTAS")
                || comando.startsWith("CREATENOTASVENTAS")) {
            return comando.startsWith("LISTAR") ? "listar_ventas" : "gestionar_ventas";
        }
        if (comando.startsWith("LISTARNOTASCOMPRAS")
                || comando.startsWith("CREATENOTASCOMPRAS")) {
            return comando.startsWith("LISTAR") ? "listar_compras" : "gestionar_compras";
        }
        if (comando.startsWith("LISTARCOMPRAS")
                || comando.startsWith("LISTARVENTAS")) {
            return "ver_reportes";
        }
        if (comando.equals("GENERAR_QR") || comando.equals("CONSULTAR_QR")) {
            return "gestionar_pagos";
        }
        return "administrar_sistema";
    }

    private record DatosCuerpo(Map<String, String> datos, List<String> errores) {
    }
}
