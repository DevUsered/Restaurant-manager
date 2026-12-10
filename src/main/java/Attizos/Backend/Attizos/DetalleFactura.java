package Attizos.Backend.Attizos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DetalleFactura {
    private Producto producto;
    private int cantidad;
    private double subtotal;
    private List<ExtraSeleccionado> extras = new ArrayList<>();

    public DetalleFactura() {}

    public DetalleFactura(Producto producto, int cantidad) {
        this(producto, cantidad, null);
    }

    public DetalleFactura(Producto producto, int cantidad, List<ExtraSeleccionado> extras) {
        this.producto = producto;
        this.cantidad = cantidad;
        setExtras(extras);
    }

    public Producto getProducto() { return producto; }

    public int getCantidad() { return cantidad; }

    public void setCantidad(int nuevaCantidad) {
        this.cantidad = nuevaCantidad;
        recalcularSubtotal();
    }

    public List<ExtraSeleccionado> getExtras() {
        if (extras == null) extras = new ArrayList<>();
        return extras;
    }

    public void setExtras(List<ExtraSeleccionado> nuevosExtras) {
        this.extras = new ArrayList<>();
        if (nuevosExtras != null) {
            for (ExtraSeleccionado ex : nuevosExtras) {
                if (ex != null && ex.getCantidadExtra() > 0) {
                    this.extras.add(ex.copiar());
                }
            }
        }
        recalcularSubtotal();
    }

    public boolean tieneExtras() {
        return extras != null && !extras.isEmpty();
    }

    public double getTotalExtrasUnitario() {
        double suma = 0.0;
        if (extras != null) {
            for (ExtraSeleccionado ex : extras) {
                suma += ex.getSubtotalPorUnidad();
            }
        }
        return suma;
    }

    public double getPrecioUnitarioConExtras() {
        double base = (producto != null) ? producto.getPrecio() : 0.0;
        return base + getTotalExtrasUnitario();
    }

    public void recalcularSubtotal() {
        this.subtotal = getPrecioUnitarioConExtras() * this.cantidad;
    }

    public boolean mismaConfiguracion(Producto otroProducto, List<ExtraSeleccionado> otrosExtras) {
        if (this.producto == null || otroProducto == null) return false;
        if (this.producto.getId() != otroProducto.getId()) return false;

        Map<String, Integer> mapaActual = new HashMap<>();
        for (ExtraSeleccionado ex : getExtras()) {
            if (ex != null && ex.getCantidadExtra() > 0) {
                mapaActual.merge(claveExtra(ex), ex.getCantidadExtra(), Integer::sum);
            }
        }

        Map<String, Integer> mapaOtro = new HashMap<>();
        if (otrosExtras != null) {
            for (ExtraSeleccionado ex : otrosExtras) {
                if (ex != null && ex.getCantidadExtra() > 0) {
                    mapaOtro.merge(claveExtra(ex), ex.getCantidadExtra(), Integer::sum);
                }
            }
        }
        return mapaActual.equals(mapaOtro);
    }

    private String claveExtra(ExtraSeleccionado ex) {
        String cod = ex.getCodigoInsumo() != null ? ex.getCodigoInsumo().trim() : "";
        String nom = ex.getNombreInsumo() != null ? ex.getNombreInsumo().trim().toLowerCase() : "";
        return cod + "|" + nom;
    }

    public boolean requiereCocina() {
        if (this.producto == null) return false;
        return this.producto.tieneReceta() || this.producto.isPromocion() || tieneExtras();
    }

    public double getSubtotal() {
        return subtotal;
    }
}