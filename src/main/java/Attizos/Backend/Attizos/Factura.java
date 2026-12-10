package Attizos.Backend.Attizos;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Factura {
    private int numeroFactura;
    private int numeroTicket;
    private LocalDateTime fecha;
    private String nombreCliente;
    private String observaciones = "";
    private ArrayList<DetalleFactura> detalles;
    private double total;
    private String estado;

    public Factura() {
        this.detalles = new ArrayList<>();
    }

    public Factura(int numeroFactura, String nombreCliente) {
        this.numeroFactura = numeroFactura;
        this.nombreCliente = nombreCliente;
        this.observaciones = "";
        this.fecha = LocalDateTime.now();
        this.estado = "Pendiente";
        this.detalles = new ArrayList<>();
        this.total = 0.0;
    }

    public boolean agregarProducto(Producto producto, int cantidad) {
        return agregarProductoConExtras(producto, cantidad, null) != null;
    }

    public DetalleFactura agregarProductoConExtras(Producto producto, int cantidad, List<ExtraSeleccionado> extras) {
        if (producto == null || cantidad <= 0) return null;
        if (detalles == null) detalles = new ArrayList<>();

        for (DetalleFactura df : detalles) {
            if (df.mismaConfiguracion(producto, extras)) {
                df.setCantidad(df.getCantidad() + cantidad);
                calcularTotal();
                return df;
            }
        }

        DetalleFactura nuevoDetalle = new DetalleFactura(producto, cantidad, extras);
        detalles.add(nuevoDetalle);
        calcularTotal();
        return nuevoDetalle;
    }

    public void eliminarProducto(Producto producto) {
        if (producto != null && detalles != null) {
            detalles.removeIf(df -> df.getProducto().getId() == producto.getId());
            calcularTotal();
        }
    }

    public void eliminarDetalle(DetalleFactura detalle) {
        if (detalle != null && detalles != null) {
            detalles.remove(detalle);
            calcularTotal();
        }
    }

    public boolean modificarCantidad(Producto producto, int nuevaCantidad) {
        if (producto == null || nuevaCantidad < 0) return false;
        for (DetalleFactura df : detalles) {
            if (df.getProducto().getId() == producto.getId() && !df.tieneExtras()) {
                df.setCantidad(nuevaCantidad);
                calcularTotal();
                return true;
            }
        }
        return false;
    }

    public boolean modificarCantidadDetalle(DetalleFactura detalle, int nuevaCantidad) {
        if (detalle == null || nuevaCantidad < 0 || detalles == null || !detalles.contains(detalle)) {
            return false;
        }
        if (nuevaCantidad == 0) {
            detalles.remove(detalle);
        } else {
            detalle.setCantidad(nuevaCantidad);
        }
        calcularTotal();
        return true;
    }

    public void recalcularTotal() {
        if (detalles != null) {
            for (DetalleFactura df : detalles) {
                df.recalcularSubtotal();
            }
        }
        calcularTotal();
    }

    private void calcularTotal() {
        this.total = 0.0;
        if (detalles == null) return;
        for (DetalleFactura df : detalles) {
            this.total += df.getSubtotal();
        }
    }

    public boolean requierePreparacion() {
        if (detalles == null || detalles.isEmpty()) return false;
        for (DetalleFactura df : detalles) {
            if (df.requiereCocina()) {
                return true;
            }
        }
        return false;
    }

    public int getNumeroFactura() { return numeroFactura; }
    public void setNumeroFactura(int numeroFactura) { this.numeroFactura = numeroFactura; }

    public int getNumeroTicket() { return numeroTicket; }
    public void setNumeroTicket(int numeroTicket) { this.numeroTicket = numeroTicket; }

    public String getNombreCliente() { return nombreCliente; }
    public void setNombreCliente(String nombreCliente) { this.nombreCliente = nombreCliente; }

    public String getObservaciones() { return observaciones != null ? observaciones : ""; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones != null ? observaciones.trim() : ""; }

    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    public ArrayList<DetalleFactura> getDetalles() { return detalles; }
    public void setDetalles(ArrayList<DetalleFactura> detalles) { this.detalles = detalles; }

    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}