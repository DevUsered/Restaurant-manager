package Attizos.Frontend.utils;

import Attizos.Backend.Attizos.*;

import javax.print.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ImpresoraTermica {

    // Ancho real en columnas Fuente A según el rollo:
    // 58mm (384 dots) = 32 cols Fuente A / 42 cols Fuente B
    // 80mm (576 dots) = 48 cols Fuente A / 64 cols Fuente B
    public static final int ANCHO_58MM = 32;
    public static final int ANCHO_80MM = 48;

    // Comandos ESC/POS estándar (Epson, Xprinter, 3nStar, Bixolon, genéricas)
    private static final byte[] ESC_INIT              = {0x1B, 0x40};       // Reset impresora
    private static final byte[] ESC_CP850             = {0x1B, 0x74, 0x02}; // Tabla caracteres CP850 (español)
    private static final byte[] FONT_A                = {0x1B, 0x4D, 0x00}; // Fuente normal (12x24)
    private static final byte[] FONT_B                = {0x1B, 0x4D, 0x01}; // Fuente micro/pequeña (9x17)
    private static final byte[] LINE_SPACING_DEFAULT  = {0x1B, 0x32};       // Interlineado normal (encabezados grandes)
    private static final byte[] LINE_SPACING_FONT_A   = {0x1B, 0x33, 27};   // Interlineado compacto Fuente A
    private static final byte[] LINE_SPACING_FONT_B   = {0x1B, 0x33, 21};   // Interlineado compacto Fuente B
    private static final byte[] ALIGN_LEFT            = {0x1B, 0x61, 0x00};
    private static final byte[] ALIGN_CENTER          = {0x1B, 0x61, 0x01};
    private static final byte[] ALIGN_RIGHT           = {0x1B, 0x61, 0x02};
    private static final byte[] BOLD_ON               = {0x1B, 0x45, 0x01};
    private static final byte[] BOLD_OFF              = {0x1B, 0x45, 0x00};
    private static final byte[] SIZE_NORMAL           = {0x1D, 0x21, 0x00}; // 1x1
    private static final byte[] SIZE_DOUBLE_H         = {0x1D, 0x21, 0x01}; // 1x ancho, 2x alto
    private static final byte[] CUT_PARTIAL           = {0x1D, 0x56, 0x42, 0x00};

    private static final DateTimeFormatter FORMATO_FECHA_CORTA = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm");

    public static boolean imprimirTicketCliente(Factura factura, int turno, String metodoPago, String nombreImpresora, int ancho) {
        try {
            byte[] data = construirBytesTicketCliente(factura, turno, metodoPago, normalizarAnchoA(ancho));
            return enviarAImpresora(data, nombreImpresora);
        } catch (Exception e) {
            System.err.println("❌ Error al imprimir ticket cliente: " + e.getMessage());
            return false;
        }
    }

    public static boolean imprimirTicketCocina(Factura factura, int turno, String metodoPago, String nombreImpresora, int ancho) {
        try {
            byte[] data = construirBytesTicketCocina(factura, turno, metodoPago, normalizarAnchoA(ancho));
            return enviarAImpresora(data, nombreImpresora);
        } catch (Exception e) {
            System.err.println("❌ Error al imprimir comanda cocina: " + e.getMessage());
            return false;
        }
    }

    public static boolean imprimirTicketDoble(Factura factura, int turno, String metodoPago, String nombreImpresora, int ancho) {
        try {
            int anchoA = normalizarAnchoA(ancho);
            byte[] ticketCliente = construirBytesTicketCliente(factura, turno, metodoPago, anchoA);
            byte[] ticketCocina  = construirBytesTicketCocina(factura, turno, metodoPago, anchoA);

            ByteArrayOutputStream combinado = new ByteArrayOutputStream(ticketCliente.length + ticketCocina.length);
            combinado.write(ticketCliente);
            combinado.write(ticketCocina);

            return enviarAImpresora(combinado.toByteArray(), nombreImpresora);
        } catch (Exception e) {
            System.err.println("❌ Error al imprimir ticket doble: " + e.getMessage());
            return false;
        }
    }

    
    public static String vistaPreviaConsola(Factura factura, int turno, String metodoPago, int ancho) {
        int anchoA = normalizarAnchoA(ancho);
        int anchoB = calcularAnchoFuenteB(anchoA);
        String sepB = "-".repeat(anchoB);
        String sepA = "-".repeat(anchoA);
        String nombreNegocio = obtenerNombreNegocio();
        String clienteReal = obtenerNombreClienteSiExiste(factura);
        String fechaStr = obtenerFechaFormateada(factura);
        String turnoStr = String.format("%03d", turno);
        String pagoInfo = (metodoPago != null && !metodoPago.trim().isEmpty()) ? (" | Pago: " + metodoPago.trim()) : "";

        StringBuilder sb = new StringBuilder();

        // --- CLIENTE ---
        sb.append("=== VISTA PREVIA CLIENTE (Fuente B: ").append(anchoB).append(" cols) ===\n");
        sb.append(centrarTexto(nombreNegocio, anchoA)).append("\n");
        sb.append(centrarTexto(clienteReal.isEmpty() ? ("N° " + turnoStr) : ("N° " + turnoStr + " - " + clienteReal.toUpperCase()), anchoA)).append("\n");
        sb.append(centrarTexto(fechaStr + pagoInfo, anchoB)).append("\n");
        sb.append(sepB).append("\n");
        sb.append(formatearEncabezadoCliente(anchoB)).append("\n");
        sb.append(sepB).append("\n");
        for (DetalleFactura df : factura.getDetalles()) {
            String base = limpiarTexto(df.getProducto().getNombreConTamano());
            String extrasTxt = formatearExtrasCliente(df);
            String desc = extrasTxt.isEmpty() ? base : (base + " | " + extrasTxt);
            for (String linea : formatearFilaClienteConCant(df.getCantidad(), desc, df.getSubtotal(), anchoB)) {
                sb.append(linea).append("\n");
            }
        }
        String obs = limpiarTexto(factura.getObservaciones());
        if (!obs.isEmpty()) {
            sb.append(sepB).append("\n");
            for (String l : envolverTexto("NOTA: " + obs, anchoB)) sb.append(l).append("\n");
        }
        sb.append(sepB).append("\n");
        sb.append(alinearDerecha("TOTAL: Bs. " + String.format("%.2f", factura.getTotal()), anchoA)).append("\n");
        sb.append(centrarTexto("¡Gracias por su preferencia!", anchoB)).append("\n\n");

        // --- COCINA ---
        sb.append("=== VISTA PREVIA COCINA (Fuente A: ").append(anchoA).append(" cols + precio mini) ===\n");
        sb.append(centrarTexto(nombreNegocio, anchoB)).append("\n");
        sb.append(centrarTexto(clienteReal.isEmpty() ? ("COMANDA #" + turnoStr) : ("#" + turnoStr + "  " + clienteReal.toUpperCase()), anchoA)).append("\n");
        sb.append(centrarTexto(fechaStr + pagoInfo, anchoB)).append("\n");
        sb.append(sepA).append("\n");

        int anchoIzqA = Math.max(20, anchoA - 6);
        int colCant = 4;
        int colDetalle = Math.max(12, anchoIzqA - colCant - 2);
        sb.append(String.format("%-" + colCant + "s %-" + colDetalle + "s ", "CANT", "PRODUCTO / EXTRAS"))
          .append(String.format("%8s", "SUBTOTAL")).append("\n");
        sb.append(sepA).append("\n");

        for (DetalleFactura df : factura.getDetalles()) {
            String cantStr = String.valueOf(df.getCantidad());
            String prodTxt = limpiarTexto(df.getProducto().getNombreConTamano());
            String extrasTxt = formatearExtrasCocina(df);
            String subStr = String.format("%8.2f", df.getSubtotal());

            if (extrasTxt.isEmpty()) {
                List<String> ls = envolverTexto(prodTxt, colDetalle);
                for (int i = 0; i < ls.size(); i++) {
                    sb.append(String.format("%-" + colCant + "s %-" + colDetalle + "s ", i == 0 ? cantStr : "", ls.get(i)))
                      .append(i == 0 ? subStr : "").append("\n");
                }
            } else if (prodTxt.length() + 3 + extrasTxt.length() <= colDetalle) {
                String izq = prodTxt + " | " + extrasTxt;
                sb.append(String.format("%-" + colCant + "s %-" + colDetalle + "s ", cantStr, izq))
                  .append(subStr).append("\n");
            } else {
                int colP = Math.max(8, (colDetalle - 3) / 2);
                int colE = colDetalle - 3 - colP;
                List<String> lP = envolverTexto(prodTxt, colP);
                List<String> lE = envolverTexto(extrasTxt, colE);
                int filas = Math.max(lP.size(), lE.size());
                for (int i = 0; i < filas; i++) {
                    String pPart = i < lP.size() ? lP.get(i) : "";
                    String ePart = i < lE.size() ? lE.get(i) : "";
                    sb.append(String.format("%-" + colCant + "s %-" + colP + "s | %-" + colE + "s ", i == 0 ? cantStr : "", pPart, ePart))
                      .append(i == 0 ? subStr : "").append("\n");
                }
            }
        }
        if (!obs.isEmpty()) {
            sb.append(sepA).append("\n");
            for (String l : envolverTexto("NOTA: " + obs, anchoA)) sb.append(l).append("\n");
        }
        sb.append(sepB).append("\n");
        sb.append(alinearDerecha("TOTAL: Bs. " + String.format("%.2f", factura.getTotal()), anchoB)).append("\n");
        return sb.toString();
    }

    // =========================================================================
    // TICKET CLIENTE (Opción C: negocio centrado arriba, columna CANT + detalle
    // en micro-fuente con extras +Precio, Total a la derecha y pie centrado)
    // =========================================================================
    private static byte[] construirBytesTicketCliente(Factura factura, int turno, String metodoPago, int anchoA) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int anchoB = calcularAnchoFuenteB(anchoA);
        String sepB = "-".repeat(anchoB);
        String nombreNegocio = obtenerNombreNegocio();
        String clienteReal = obtenerNombreClienteSiExiste(factura);
        String fechaStr = obtenerFechaFormateada(factura);
        String turnoStr = String.format("%03d", turno);
        String pagoInfo = (metodoPago != null && !metodoPago.trim().isEmpty()) ? (" | Pago: " + metodoPago.trim()) : "";

        out.write(ESC_INIT);
        out.write(ESC_CP850);

        // 1. Nombre del negocio siempre centrado arriba
        out.write(ALIGN_CENTER);
        out.write(FONT_A);
        out.write(LINE_SPACING_FONT_A);
        out.write(BOLD_ON);
        out.write(SIZE_NORMAL);
        escribirLinea(out, nombreNegocio);

        // 2. Turno + Nombre del cliente (solo si tiene nombre; si es Sin Nombre se omite)
        out.write(LINE_SPACING_DEFAULT);
        out.write(SIZE_DOUBLE_H);
        if (clienteReal.isEmpty()) {
            escribirLinea(out, "N° " + turnoStr);
        } else {
            String tituloConCliente = "N° " + turnoStr + " - " + clienteReal.toUpperCase();
            if (tituloConCliente.length() <= anchoA) {
                escribirLinea(out, tituloConCliente);
            } else {
                escribirLinea(out, "N° " + turnoStr);
                for (String lineaCli : envolverTexto(clienteReal.toUpperCase(), anchoA)) {
                    escribirLinea(out, lineaCli);
                }
            }
        }
        out.write(SIZE_NORMAL);
        out.write(BOLD_OFF);

        // 3. Fecha y método de pago en Fuente B (micro)
        out.write(FONT_B);
        out.write(LINE_SPACING_FONT_B);
        escribirLinea(out, fechaStr + pagoInfo);

        // 4. Tabla en Fuente B con cabecera CANT | PRODUCTO | SUBTOTAL
        out.write(ALIGN_LEFT);
        escribirLinea(out, sepB);
        out.write(BOLD_ON);
        escribirLinea(out, formatearEncabezadoCliente(anchoB));
        out.write(BOLD_OFF);
        escribirLinea(out, sepB);

        for (DetalleFactura df : factura.getDetalles()) {
            Producto p = df.getProducto();
            String base = limpiarTexto(p.getNombreConTamano());
            String extrasTxt = formatearExtrasCliente(df);
            String descripcion = extrasTxt.isEmpty() ? base : (base + " | " + extrasTxt);

            for (String linea : formatearFilaClienteConCant(df.getCantidad(), descripcion, df.getSubtotal(), anchoB)) {
                escribirLinea(out, linea);
            }

            if (p.isPromocion() && p instanceof Promocion promo && promo.getProductosCombo() != null) {
                for (DetalleCombo dc : promo.getProductosCombo()) {
                    int cantTotalItem = dc.getCantidad() * df.getCantidad();
                    String detalleInterno = "     -> " + cantTotalItem + "x " + limpiarTexto(dc.getProducto().getNombreConTamano());
                    for (String subLinea : envolverTexto(detalleInterno, anchoB)) {
                        escribirLinea(out, subLinea);
                    }
                }
            }
        }

        // 5. Nota opcional del pedido
        String obs = limpiarTexto(factura.getObservaciones());
        if (!obs.isEmpty()) {
            escribirLinea(out, sepB);
            out.write(BOLD_ON);
            for (String lineaObs : envolverTexto("NOTA: " + obs, anchoB)) {
                escribirLinea(out, lineaObs);
            }
            out.write(BOLD_OFF);
        }

        escribirLinea(out, sepB);

        // 6. Total alineado a la derecha
        out.write(ALIGN_RIGHT);
        out.write(FONT_A);
        out.write(LINE_SPACING_DEFAULT);
        out.write(BOLD_ON);
        out.write(SIZE_DOUBLE_H);
        escribirLinea(out, "TOTAL: Bs. " + String.format("%.2f", factura.getTotal()));
        out.write(SIZE_NORMAL);
        out.write(BOLD_OFF);

        // 7. Pie centrado en Fuente B + avance mínimo de corte
        out.write(ALIGN_CENTER);
        out.write(FONT_B);
        out.write(LINE_SPACING_FONT_B);
        escribirLinea(out, "¡Gracias por su preferencia!");
        escribirLinea(out, "");

        out.write(CUT_PARTIAL);
        return out.toByteArray();
    }

    // =========================================================================
    // COMANDA COCINA (Negocio centrado arriba, cliente destacado si tiene nombre,
    // fecha/pago en Fuente B, tabla con cabecera CANT | PRODUCTO / EXTRAS en
    // Fuente A más grande y SUBTOTAL pequeño en Fuente B a la derecha)
    // =========================================================================
    private static byte[] construirBytesTicketCocina(Factura factura, int turno, String metodoPago, int anchoA) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int anchoB = calcularAnchoFuenteB(anchoA);
        String sepA = "-".repeat(anchoA);
        String sepB = "-".repeat(anchoB);
        String nombreNegocio = obtenerNombreNegocio();
        String clienteReal = obtenerNombreClienteSiExiste(factura);
        String fechaStr = obtenerFechaFormateada(factura);
        String turnoStr = String.format("%03d", turno);
        String pagoInfo = (metodoPago != null && !metodoPago.trim().isEmpty()) ? (" | " + metodoPago.trim()) : "";

        out.write(ESC_INIT);
        out.write(ESC_CP850);

        // 1. Nombre del negocio centrado arriba (compacto en Fuente B negrita)
        out.write(ALIGN_CENTER);
        out.write(FONT_B);
        out.write(LINE_SPACING_FONT_B);
        out.write(BOLD_ON);
        escribirLinea(out, nombreNegocio);

        // 2. Comanda + Nombre del cliente (más grande si existe; si es Sin Nombre se omite)
        out.write(FONT_A);
        out.write(LINE_SPACING_DEFAULT);
        out.write(SIZE_DOUBLE_H);
        if (clienteReal.isEmpty()) {
            escribirLinea(out, "COMANDA #" + turnoStr);
        } else {
            String lineaHeader = "#" + turnoStr + "  " + clienteReal.toUpperCase();
            if (lineaHeader.length() <= anchoA) {
                escribirLinea(out, lineaHeader);
            } else {
                escribirLinea(out, "COMANDA #" + turnoStr);
                for (String lineaCli : envolverTexto(clienteReal.toUpperCase(), anchoA)) {
                    escribirLinea(out, lineaCli);
                }
            }
        }
        out.write(SIZE_NORMAL);
        out.write(BOLD_OFF);

        // 3. Fecha y método de pago lo más pequeños posibles (Fuente B)
        out.write(FONT_B);
        out.write(LINE_SPACING_FONT_B);
        escribirLinea(out, fechaStr + pagoInfo);

        // 4. Tabla de cocina:
        //    Izquierda (Fuente A): CANT (4) + " " + PRODUCTO | EXTRAS (colDetalle) + " " = anchoIzqA (42 chars = 504 dots)
        //    Derecha   (Fuente B): SUBTOTAL / precio (8 chars = 72 dots) -> 504 + 72 = 576 dots exactos
        out.write(ALIGN_LEFT);
        out.write(FONT_A);
        out.write(LINE_SPACING_FONT_A);
        escribirLinea(out, sepA);

        int anchoIzqA = Math.max(20, anchoA - 6);
        int colCant = 4;
        int colDetalle = Math.max(12, anchoIzqA - colCant - 2);

        out.write(BOLD_ON);
        escribirSinSalto(out, String.format("%-" + colCant + "s %-" + colDetalle + "s ", "CANT", "PRODUCTO / EXTRAS"));
        out.write(FONT_B);
        escribirLinea(out, String.format("%8s", "SUBTOTAL"));
        out.write(BOLD_OFF);

        out.write(FONT_A);
        escribirLinea(out, sepA);

        for (DetalleFactura df : factura.getDetalles()) {
            Producto p = df.getProducto();
            String cantStr = String.valueOf(df.getCantidad());
            String prodTxt = limpiarTexto(p.getNombreConTamano());
            String extrasTxt = formatearExtrasCocina(df);
            String precioMini = String.format("%8.2f", df.getSubtotal());

            if (extrasTxt.isEmpty()) {
                List<String> lineasProd = envolverTexto(prodTxt, colDetalle);
                for (int i = 0; i < lineasProd.size(); i++) {
                    out.write(FONT_A);
                    out.write(BOLD_OFF);
                    if (i == 0) {
                        out.write(BOLD_ON);
                        escribirSinSalto(out, String.format("%-" + colCant + "s ", cantStr));
                        out.write(BOLD_OFF);
                        escribirSinSalto(out, String.format("%-" + colDetalle + "s ", lineasProd.get(i)));
                        out.write(FONT_B);
                        escribirLinea(out, precioMini);
                    } else {
                        escribirLinea(out, String.format("%-" + colCant + "s %s", "", lineasProd.get(i)));
                    }
                }
            } else if (prodTxt.length() + 3 + extrasTxt.length() <= colDetalle) {
                int relleno = colDetalle - (prodTxt.length() + 3 + extrasTxt.length());
                out.write(FONT_A);
                out.write(BOLD_ON);
                escribirSinSalto(out, String.format("%-" + colCant + "s ", cantStr));
                out.write(BOLD_OFF);
                escribirSinSalto(out, prodTxt + " | ");
                out.write(BOLD_ON);
                escribirSinSalto(out, extrasTxt);
                out.write(BOLD_OFF);
                escribirSinSalto(out, " ".repeat(relleno + 1));
                out.write(FONT_B);
                escribirLinea(out, precioMini);
            } else {
                int colProd = Math.max(8, (colDetalle - 3) / 2);
                int colExt = colDetalle - 3 - colProd;
                List<String> lineasProd = envolverTexto(prodTxt, colProd);
                List<String> lineasExt = envolverTexto(extrasTxt, colExt);
                int filas = Math.max(lineasProd.size(), lineasExt.size());

                for (int i = 0; i < filas; i++) {
                    String pPart = i < lineasProd.size() ? lineasProd.get(i) : "";
                    String ePart = i < lineasExt.size() ? lineasExt.get(i) : "";

                    out.write(FONT_A);
                    if (i == 0) {
                        out.write(BOLD_ON);
                        escribirSinSalto(out, String.format("%-" + colCant + "s ", cantStr));
                        out.write(BOLD_OFF);
                    } else {
                        out.write(BOLD_OFF);
                        escribirSinSalto(out, String.format("%-" + colCant + "s ", ""));
                    }
                    escribirSinSalto(out, String.format("%-" + colProd + "s | ", pPart));
                    out.write(BOLD_ON);
                    escribirSinSalto(out, String.format("%-" + colExt + "s ", ePart));
                    out.write(BOLD_OFF);

                    if (i == 0) {
                        out.write(FONT_B);
                        escribirLinea(out, precioMini);
                    } else {
                        escribirLinea(out, "");
                    }
                }
            }

            if (p.isPromocion() && p instanceof Promocion promo && promo.getProductosCombo() != null) {
                out.write(FONT_A);
                out.write(BOLD_OFF);
                for (DetalleCombo dc : promo.getProductosCombo()) {
                    int cantTotalItem = dc.getCantidad() * df.getCantidad();
                    String detalleInterno = "     -> " + cantTotalItem + "x " + limpiarTexto(dc.getProducto().getNombreConTamano());
                    for (String subLinea : envolverTexto(detalleInterno, anchoA)) {
                        escribirLinea(out, subLinea);
                    }
                }
            }
        }

        // 5. Nota opcional del pedido (resaltada en negrita Fuente A)
        String obs = limpiarTexto(factura.getObservaciones());
        if (!obs.isEmpty()) {
            out.write(FONT_A);
            out.write(LINE_SPACING_FONT_A);
            escribirLinea(out, sepA);
            out.write(BOLD_ON);
            for (String lineaObs : envolverTexto("NOTA: " + obs, anchoA)) {
                escribirLinea(out, lineaObs);
            }
            out.write(BOLD_OFF);
        }

        // 6. Total en pequeño (Fuente B negrita) alineado a la derecha
        out.write(FONT_B);
        out.write(LINE_SPACING_FONT_B);
        escribirLinea(out, sepB);
        out.write(ALIGN_RIGHT);
        out.write(BOLD_ON);
        escribirLinea(out, "TOTAL: Bs. " + String.format("%.2f", factura.getTotal()));
        out.write(BOLD_OFF);
        escribirLinea(out, "");

        out.write(CUT_PARTIAL);
        return out.toByteArray();
    }

    private static String formatearEncabezadoCliente(int anchoB) {
        int colCant = 4;
        int colSub = 8;
        int colDesc = Math.max(12, anchoB - colCant - colSub - 2);
        return String.format("%-" + colCant + "s %-" + colDesc + "s %" + colSub + "s", "CANT", "PRODUCTO", "SUBTOTAL");
    }

    private static List<String> formatearFilaClienteConCant(int cantidad, String descripcion, double subtotal, int anchoB) {
        int colCant = 4;
        int colSub = 8;
        int colDesc = Math.max(12, anchoB - colCant - colSub - 2);

        String cantStr = String.valueOf(cantidad);
        String subStr = String.format("%.2f", subtotal);
        List<String> lineas = envolverTexto(limpiarTexto(descripcion), colDesc);
        List<String> resultado = new ArrayList<>();

        for (int i = 0; i < lineas.size(); i++) {
            if (i == 0) {
                resultado.add(String.format("%-" + colCant + "s %-" + colDesc + "s %" + colSub + "s",
                        cantStr, lineas.get(i), subStr));
            } else {
                resultado.add(String.format("%-" + colCant + "s %s", "", lineas.get(i)));
            }
        }
        return resultado;
    }

    private static String formatearExtrasCliente(DetalleFactura df) {
        if (df == null || !df.tieneExtras()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < df.getExtras().size(); i++) {
            ExtraSeleccionado ex = df.getExtras().get(i);
            if (i > 0) sb.append(", ");
            sb.append("+");
            if (ex.getCantidadExtra() > 1) sb.append(ex.getCantidadExtra()).append("x ");
            sb.append(limpiarTexto(ex.getNombreInsumo()));
            double montoEx = ex.getSubtotalPorUnidad() * df.getCantidad();
            if (montoEx > 0.0001) {
                sb.append("(+").append(String.format("%.2f", montoEx)).append(")");
            }
        }
        return sb.toString();
    }

    private static String formatearExtrasCocina(DetalleFactura df) {
        if (df == null || !df.tieneExtras()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < df.getExtras().size(); i++) {
            ExtraSeleccionado ex = df.getExtras().get(i);
            if (i > 0) sb.append(", ");
            sb.append("+");
            if (ex.getCantidadExtra() > 1) sb.append(ex.getCantidadExtra()).append("x ");
            sb.append(limpiarTexto(ex.getNombreInsumo()));
        }
        return sb.toString();
    }

    private static int normalizarAnchoA(int ancho) {
        if (ancho <= 34) return ANCHO_58MM;
        return Math.max(ancho, ANCHO_80MM);
    }

    private static int calcularAnchoFuenteB(int anchoA) {
        return (anchoA * 4) / 3;
    }

    private static boolean enviarAImpresora(byte[] rawBytes, String nombreImpresora) throws PrintException {
        PrintService servicio = buscarImpresora(nombreImpresora);
        if (servicio == null) {
            System.err.println("❌ No se encontró ninguna impresora térmica disponible.");
            return false;
        }
        DocPrintJob job = servicio.createPrintJob();
        Doc doc = new SimpleDoc(rawBytes, DocFlavor.BYTE_ARRAY.AUTOSENSE, null);
        job.print(doc, null);
        return true;
    }

    public static PrintService buscarImpresora(String nombreParcial) {
        if (nombreParcial != null && !nombreParcial.trim().isEmpty()) {
            PrintService[] servicios = PrintServiceLookup.lookupPrintServices(null, null);
            String filtro = nombreParcial.trim().toLowerCase();
            for (PrintService ps : servicios) {
                if (ps.getName().toLowerCase().contains(filtro)) {
                    return ps;
                }
            }
        }
        return PrintServiceLookup.lookupDefaultPrintService();
    }

    public static List<String> listarImpresorasInstaladas() {
        List<String> nombres = new ArrayList<>();
        for (PrintService ps : PrintServiceLookup.lookupPrintServices(null, null)) {
            nombres.add(ps.getName());
        }
        return nombres;
    }

    private static String alinearDerecha(String texto, int ancho) {
        if (texto.length() >= ancho) return texto;
        return " ".repeat(ancho - texto.length()) + texto;
    }

    private static String centrarTexto(String texto, int ancho) {
        if (texto.length() >= ancho) return texto;
        int pad = (ancho - texto.length()) / 2;
        return " ".repeat(pad) + texto;
    }

    private static List<String> envolverTexto(String texto, int maxAncho) {
        List<String> lineas = new ArrayList<>();
        if (texto == null || texto.isEmpty()) {
            lineas.add("");
            return lineas;
        }
        String[] palabras = texto.trim().split("\\s+");
        StringBuilder actual = new StringBuilder();

        for (String palabra : palabras) {
            if (palabra.length() > maxAncho) {
                if (actual.length() > 0) {
                    lineas.add(actual.toString());
                    actual.setLength(0);
                }
                int idx = 0;
                while (idx < palabra.length()) {
                    int fin = Math.min(idx + maxAncho, palabra.length());
                    lineas.add(palabra.substring(idx, fin));
                    idx = fin;
                }
            } else if (actual.length() == 0) {
                actual.append(palabra);
            } else if (actual.length() + 1 + palabra.length() <= maxAncho) {
                actual.append(" ").append(palabra);
            } else {
                lineas.add(actual.toString());
                actual.setLength(0);
                actual.append(palabra);
            }
        }
        if (actual.length() > 0) {
            lineas.add(actual.toString());
        }
        return lineas;
    }

    private static String obtenerNombreNegocio() {
        String nombre = App.getNombre();
        return (nombre != null && !nombre.trim().isEmpty()) ? nombre.trim().toUpperCase() : "CRAFT POS";
    }

    private static String obtenerNombreClienteSiExiste(Factura factura) {
        String nombre = limpiarTexto(factura != null ? factura.getNombreCliente() : "");
        if (nombre.isEmpty() || nombre.equalsIgnoreCase("Sin Nombre") || nombre.equalsIgnoreCase("Cliente")) {
            return "";
        }
        return nombre;
    }

    private static String obtenerFechaFormateada(Factura factura) {
        LocalDateTime fechaSegura = (factura != null && factura.getFecha() != null) ? factura.getFecha() : LocalDateTime.now();
        return fechaSegura.format(FORMATO_FECHA_CORTA);
    }

    private static String limpiarTexto(String s) {
        return s == null ? "" : s.replace("\n", " ").replace("\r", " ").trim();
    }

    private static void escribirSinSalto(ByteArrayOutputStream out, String texto) throws IOException {
        out.write(codificarCP850(texto));
    }

    private static void escribirLinea(ByteArrayOutputStream out, String texto) throws IOException {
        out.write(codificarCP850(texto));
        out.write('\n');
    }

    private static byte[] codificarCP850(String texto) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case 'á' -> buf.write(0xA0);
                case 'é' -> buf.write(0x82);
                case 'í' -> buf.write(0xA1);
                case 'ó' -> buf.write(0xA2);
                case 'ú' -> buf.write(0xA3);
                case 'Á' -> buf.write(0xB5);
                case 'É' -> buf.write(0x90);
                case 'Í' -> buf.write(0xD6);
                case 'Ó' -> buf.write(0xE0);
                case 'Ú' -> buf.write(0xE9);
                case 'ñ' -> buf.write(0xA4);
                case 'Ñ' -> buf.write(0xA5);
                case 'ü' -> buf.write(0x81);
                case 'Ü' -> buf.write(0x9A);
                case '¡' -> buf.write(0xAD);
                case '¿' -> buf.write(0xA8);
                case '°' -> buf.write(0xF8);
                default  -> buf.write(c < 128 ? c : '?');
            }
        }
        return buf.toByteArray();
    }
}