package Attizos.Backend.Attizos;

import java.util.Objects;

public class ExtraSeleccionado {
    private String codigoInsumo;
    private String nombreInsumo;
    private double precioUnitario;
    private double cantidadInsumo;
    private String unidad;
    private int cantidadExtra;

    public ExtraSeleccionado() {
        this.cantidadExtra = 1;
    }

    public ExtraSeleccionado(String codigoInsumo, String nombreInsumo, double precioUnitario,
                             double cantidadInsumo, String unidad, int cantidadExtra) {
        this.codigoInsumo = codigoInsumo;
        this.nombreInsumo = nombreInsumo;
        this.precioUnitario = precioUnitario;
        this.cantidadInsumo = cantidadInsumo;
        this.unidad = unidad != null ? unidad : "";
        this.cantidadExtra = Math.max(1, cantidadExtra);
    }

    public static ExtraSeleccionado desdeInsumo(Insumo insumo, int cantidadExtra) {
        return new ExtraSeleccionado(
                insumo.getCodigo(),
                insumo.getNombre(),
                insumo.getPrecioExtra(),
                insumo.getCantidadExtra(),
                insumo.getUnidad(),
                cantidadExtra
        );
    }

    public ExtraSeleccionado copiar() {
        return new ExtraSeleccionado(codigoInsumo, nombreInsumo, precioUnitario, cantidadInsumo, unidad, cantidadExtra);
    }

    public double getSubtotalPorUnidad() {
        return precioUnitario * cantidadExtra;
    }

    public double getConsumoInsumoPorUnidad() {
        return cantidadInsumo * cantidadExtra;
    }

    public String getCodigoInsumo() { return codigoInsumo; }
    public void setCodigoInsumo(String codigoInsumo) { this.codigoInsumo = codigoInsumo; }

    public String getNombreInsumo() { return nombreInsumo; }
    public void setNombreInsumo(String nombreInsumo) { this.nombreInsumo = nombreInsumo; }

    public double getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(double precioUnitario) { this.precioUnitario = precioUnitario; }

    public double getCantidadInsumo() { return cantidadInsumo; }
    public void setCantidadInsumo(double cantidadInsumo) { this.cantidadInsumo = cantidadInsumo; }

    public String getUnidad() { return unidad != null ? unidad : ""; }
    public void setUnidad(String unidad) { this.unidad = unidad; }

    public int getCantidadExtra() { return cantidadExtra; }
    public void setCantidadExtra(int cantidadExtra) { this.cantidadExtra = Math.max(1, cantidadExtra); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExtraSeleccionado that)) return false;
        return cantidadExtra == that.cantidadExtra
                && Objects.equals(codigoInsumo, that.codigoInsumo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(codigoInsumo, cantidadExtra);
    }
}