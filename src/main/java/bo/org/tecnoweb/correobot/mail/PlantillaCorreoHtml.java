package bo.org.tecnoweb.correobot.mail;

import java.util.Set;

public class PlantillaCorreoHtml {

    public String crearRespuesta(String texto) {
        String tabla = crearTablaSiAplica(texto);
        if (tabla != null) {
            return envolver(tabla);
        }

        String titulo = obtenerTitulo(texto);
        String color = texto.startsWith("Error") ? "#b91c1c" : "#166534";
        String fondo = texto.startsWith("Error") ? "#fef2f2" : "#f0fdf4";

        return envolver("""
                <div style="border-left:5px solid %s;background:%s;border-radius:8px;
                            padding:18px 20px;margin-bottom:20px;">
                    <h2 style="margin:0 0 12px;color:%s;font-size:20px;">%s</h2>
                    <div style="white-space:pre-wrap;color:#334155;font-size:15px;
                                line-height:1.65;">%s</div>
                </div>
                """.formatted(
                color,
                fondo,
                color,
                escapar(titulo),
                escapar(texto)
        ));
    }

    public String crearAyuda() {
        return crearAyuda("administrador", Set.of(
                "administrar_sistema",
                "crear_clientes",
                "listar_clientes",
                "gestionar_mascotas",
                "listar_mascotas",
                "gestionar_productos",
                "listar_productos",
                "gestionar_inventarios",
                "listar_inventarios",
                "gestionar_ventas",
                "listar_ventas",
                "gestionar_compras",
                "listar_compras",
                "gestionar_pagos",
                "ver_reportes"
        ));
    }

    public String crearAyuda(String rol, Set<String> permisos) {
        if (rol == null) {
            String comandos = tarjeta(
                    "Registro inicial",
                    "Su correo aun no esta registrado. Puede crear una cuenta de cliente.",
                    """
                    CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email]
                    """
            );

            return envolver(contenedorAyuda(
                    "Guia de comandos",
                    "Rol detectado: no registrado. Para roles especiales, un administrador debe crear la cuenta.",
                    comandos
            ));
        }

        StringBuilder comandos = new StringBuilder();

        agregarTarjetaSi(comandos, "administrador".equalsIgnoreCase(rol), "Registro de clientes",
                "Crear cuentas. Solo el administrador puede asignar rol especial.",
                """
                CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email]
                CREATECLIENTES[nombre, apellido, ci, genero, fecha_nacimiento, email, rol]
                """);
        agregarTarjetaSi(comandos, permisos.contains("listar_clientes"), "Clientes",
                "Consultar clientes registrados.",
                "LISTARCLIENTES[*]");
        agregarTarjetaSi(comandos,
                permisos.contains("gestionar_mascotas") || permisos.contains("listar_mascotas"),
                "Mascotas",
                "Crear especies, razas y mascotas; listar mascotas segun permisos.",
                comandosPorPermiso(permisos, "gestionar_mascotas", """
                        CREATEESPECIES[Perro]
                        CREATERAZAS[Bulldog,1]
                        CREATEMASCOTAS[Pacho,10.5,Blanco,2020-10-10,https://foto.com/pacho.jpg,1,1]
                        """)
                        + comandosPorPermiso(permisos, "listar_mascotas", "LISTARMASCOTAS[*]\n"));
        agregarTarjetaSi(comandos,
                !"cliente".equalsIgnoreCase(rol)
                        && (permisos.contains("gestionar_productos") || permisos.contains("listar_productos")),
                "Productos",
                "Gestion y consulta de medicamentos.",
                comandosPorPermiso(permisos, "gestionar_productos", """
                        CREATECATEGORIAS[Medicamentos]
                        CREATEMEDICAMENTOS[Amoxicilina 500mg,500mg,Labs ATI,2028-12-01,0,1]
                        """)
                        + comandosPorPermiso(permisos, "listar_productos", "LISTARMEDICAMENTOS[*]\n"));
        agregarTarjetaSi(comandos,
                permisos.contains("gestionar_inventarios") || permisos.contains("listar_inventarios"),
                "Inventario",
                "Almacenes, proveedores y stock.",
                comandosPorPermiso(permisos, "gestionar_inventarios", """
                        CREATEALMACENES[Almacen Central,Clinica,Principal]
                        CREATEPROVEEDORES[Proveedor Demo,Bolivia,70000000,proveedor@demo.com,Av Siempre Viva]
                        CREATEINVENTARIOS[1,1,20,15.50]
                        """)
                        + comandosPorPermiso(permisos, "listar_inventarios", "LISTARINVENTARIOS[*]\n"));
        agregarTarjetaSi(comandos,
                permisos.contains("gestionar_ventas") || permisos.contains("listar_ventas"),
                "Ventas",
                "Notas de venta.",
                comandosPorPermiso(permisos, "gestionar_ventas", "CREATENOTASVENTAS[1,1,,0.25]\n")
                        + comandosPorPermiso(permisos, "listar_ventas", "LISTARNOTASVENTAS[*]\n"));
        agregarTarjetaSi(comandos,
                permisos.contains("gestionar_compras") || permisos.contains("listar_compras"),
                "Compras",
                "Notas de compra.",
                comandosPorPermiso(permisos, "gestionar_compras", "CREATENOTASCOMPRAS[1,1,1,100.00]\n")
                        + comandosPorPermiso(permisos, "listar_compras", "LISTARNOTASCOMPRAS[*]\n"));
        agregarTarjetaSi(comandos, permisos.contains("gestionar_pagos"), "Pagos QR",
                "Generar QR y consultar estado.",
                """
                Asunto: GENERAR_QR
                Cuerpo:
                ci: 12345678
                nota_venta_id: 1
                nombre: Gonzalo Quispe
                telefono: 70000000
                monto: 0.25
                concepto: Pago nota venta 1

                Asunto: CONSULTAR_QR
                Cuerpo:
                transaccion: 9533560
                """);
        agregarTarjetaSi(comandos, permisos.contains("ver_reportes"), "Reportes",
                "Estadisticas solicitadas en la documentacion.",
                """
                LISTARCOMPRASPORMES[*]
                LISTARCOMPRASPORPROVEEDOR[*]
                LISTARVENTASPORCLIENTE[*]
                LISTARVENTASPORMES[*]
                """);
        agregarTarjetaSi(comandos, permisos.contains("administrar_sistema"), "Compatibilidad docente",
                "Comandos tecnicos antiguos conservados para la materia.",
                """
                LISPER["*"]
                INSPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                BUSPER["ci"]
                MODPER["ci","nombres","apellidos","tipo","telefono","celular","correo"]
                ELIPER["ci"]
                """);

        comandos.append(tarjeta(
                "Permisos",
                "Cada comando se valida con el rol del correo remitente.",
                """
                administrador: todo
                veterinario: mascotas, productos, inventario, ventas y reportes
                cliente: registro, listados basicos y pagos
                """
        ));

        return envolver(contenedorAyuda(
                "Guia de comandos",
                "Rol detectado: " + rol + ". Se muestran solo los comandos disponibles para este correo.",
                comandos.toString()
        ));
    }

    private String contenedorAyuda(String titulo, String descripcion, String comandos) {
        return """
                <div style="margin-bottom:24px;">
                    <h1 style="margin:0 0 8px;color:#0f172a;font-size:26px;">%s</h1>
                    <p style="margin:0;color:#64748b;line-height:1.6;">
                        %s Escribe el comando en el asunto. Cuando corresponda, coloca los
                        datos en el cuerpo usando el formato <strong>campo: valor</strong>.
                    </p>
                </div>

                %s

                <div style="background:#fffbeb;border:1px solid #fde68a;border-radius:8px;
                            padding:14px 16px;margin-top:24px;color:#92400e;">
                    <strong>Importante:</strong> la confirmacion automatica del pago
                    requiere una URL callback HTTPS publica.
                </div>
                """.formatted(escapar(titulo), escapar(descripcion), comandos);
    }

    private void agregarTarjetaSi(
            StringBuilder comandos,
            boolean condicion,
            String titulo,
            String descripcion,
            String ejemplo
    ) {
        if (!condicion || ejemplo == null || ejemplo.isBlank()) {
            return;
        }

        comandos.append(tarjeta(titulo, descripcion, ejemplo));
    }

    private String comandosPorPermiso(Set<String> permisos, String permiso, String comandos) {
        return permisos.contains(permiso) ? comandos : "";
    }

    private String crearTablaSiAplica(String texto) {
        if (texto == null || !texto.contains("-----------------------------")) {
            return null;
        }

        String[] partes = texto.split("-----------------------------");
        java.util.List<java.util.Map<String, String>> filas = new java.util.ArrayList<>();
        java.util.List<String> columnas = new java.util.ArrayList<>();
        String titulo = partes[0].split("\\R", 2)[0].replace(":", "").trim();

        for (String parte : partes) {
            java.util.Map<String, String> fila = new java.util.LinkedHashMap<>();

            for (String linea : parte.split("\\R")) {
                int separador = linea.indexOf(':');
                if (separador <= 0) {
                    continue;
                }

                String clave = linea.substring(0, separador).trim();
                String valor = linea.substring(separador + 1).trim();

                if (!clave.isBlank() && !valor.isBlank()) {
                    fila.put(clave, valor);
                    if (!columnas.contains(clave)) {
                        columnas.add(clave);
                    }
                }
            }

            if (!fila.isEmpty()) {
                filas.add(fila);
            }
        }

        if (filas.isEmpty()) {
            return null;
        }

        StringBuilder html = new StringBuilder();
        html.append("<h2 style=\"color:#0f172a;margin-top:0;\">").append(escapar(titulo)).append("</h2>");
        html.append("<div style=\"overflow-x:auto;\"><table style=\"width:100%;border-collapse:collapse;font-size:14px;\">");
        html.append("<thead><tr style=\"background:#1d4ed8;color:white;\">");
        for (String columna : columnas) {
            html.append("<th style=\"padding:10px;border:1px solid #cbd5e1;text-align:left;\">")
                    .append(escapar(columna))
                    .append("</th>");
        }
        html.append("</tr></thead><tbody>");

        for (java.util.Map<String, String> fila : filas) {
            html.append("<tr>");
            for (String columna : columnas) {
                html.append("<td style=\"padding:9px;border:1px solid #e2e8f0;color:#334155;\">")
                        .append(escapar(fila.getOrDefault(columna, "")))
                        .append("</td>");
            }
            html.append("</tr>");
        }

        html.append("</tbody></table></div>");
        return html.toString();
    }

    private String tarjeta(String comando, String descripcion, String ejemplo) {
        return """
                <div style="border:1px solid #e2e8f0;border-radius:10px;padding:18px;
                            margin-bottom:14px;background:#ffffff;">
                    <div style="display:inline-block;background:#dbeafe;color:#1e40af;
                                border-radius:6px;padding:5px 9px;font-family:Consolas,
                                monospace;font-weight:bold;">%s</div>
                    <p style="margin:12px 0;color:#475569;line-height:1.55;">%s</p>
                    <pre style="margin:0;background:#0f172a;color:#e2e8f0;border-radius:7px;
                                padding:13px;white-space:pre-wrap;font-family:Consolas,
                                monospace;font-size:13px;line-height:1.5;">%s</pre>
                </div>
                """.formatted(
                escapar(comando),
                escapar(descripcion),
                escapar(ejemplo.strip())
        );
    }

    private String envolver(String contenido) {
        return """
                <!DOCTYPE html>
                <html>
                <body style="margin:0;padding:0;background:#f1f5f9;
                             font-family:Arial,Helvetica,sans-serif;">
                    <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"
                           style="background:#f1f5f9;padding:24px 10px;">
                        <tr>
                            <td align="center">
                                <table role="presentation" width="100%%" cellspacing="0"
                                       cellpadding="0" style="max-width:700px;background:#ffffff;
                                       border-radius:12px;box-shadow:0 4px 18px rgba(15,23,42,.08);">
                                    <tr>
                                        <td style="background:#1d4ed8;color:#ffffff;padding:20px 26px;
                                                   border-radius:12px 12px 0 0;">
                                            <strong style="font-size:20px;">CorreoBot TecnoWeb</strong>
                                            <div style="font-size:13px;opacity:.85;margin-top:4px;">
                                                Sistema de atencion por correo
                                            </div>
                                        </td>
                                    </tr>
                                    <tr>
                                        <td style="padding:26px;">
                                            %s
                                        </td>
                                    </tr>
                                    <tr>
                                        <td style="padding:16px 26px;border-top:1px solid #e2e8f0;
                                                   color:#94a3b8;font-size:12px;text-align:center;">
                                            Respuesta generada automaticamente por CorreoBot TecnoWeb
                                        </td>
                                    </tr>
                                </table>
                            </td>
                        </tr>
                    </table>
                </body>
                </html>
                """.formatted(contenido);
    }

    private String obtenerTitulo(String texto) {
        if (texto.startsWith("Error")) {
            return "No se pudo completar la solicitud";
        }
        if (texto.startsWith("Exito")) {
            return "Operacion completada";
        }
        if (texto.startsWith("QR generado")) {
            return "QR generado correctamente";
        }
        return "Resultado de la solicitud";
    }

    private String escapar(String valor) {
        if (valor == null) {
            return "";
        }

        return valor
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
