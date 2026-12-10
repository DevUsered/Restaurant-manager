package Attizos.Backend.Attizos;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Insumo {
    private String codigo;
    private String nombre;
    private String categoria;
    private double stockActual;
    private double stockMinimo;
    private double stockMaximo;
    private LocalDate fechaVencimiento;

    public String estado;
    private String unidad;

    private boolean esExtra = false;
    private double precioExtra = 0.0;
    private double cantidadExtra = 0.0;

    public Insumo() {}

    public Insumo(String codigo, String nombre, String categoria, String unidad,
                  double stockActual, double stockMinimo, double stockMaximo,
                  LocalDate fechaVencimiento) {
        this.codigo = codigo;
        this.nombre = nombre;
        this.categoria = categoria;
        this.unidad = unidad;
        this.stockActual = stockActual;
        this.stockMinimo = stockMinimo;
        this.stockMaximo = stockMaximo;
        this.fechaVencimiento = fechaVencimiento;
    }

    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getCategoria() { return categoria; }
    public String getUnidad() { return unidad; }
    public double getStockActual() { return stockActual; }
    public double getStockMinimo() { return stockMinimo; }
    public double getStockMaximo() { return stockMaximo; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }

    public boolean isEsExtra() { return esExtra; }
    public void setEsExtra(boolean esExtra) { this.esExtra = esExtra; }

    public double getPrecioExtra() { return precioExtra; }
    public void setPrecioExtra(double precioExtra) { this.precioExtra = precioExtra; }

    public double getCantidadExtra() { return cantidadExtra; }
    public void setCantidadExtra(double cantidadExtra) { this.cantidadExtra = cantidadExtra; }

    public boolean isVencido() {
        return fechaVencimiento != null && fechaVencimiento.isBefore(LocalDate.now());
    }

    public boolean isPorVencer() {
        if (fechaVencimiento == null || isVencido()) return false;
        long diasRestantes = ChronoUnit.DAYS.between(LocalDate.now(), fechaVencimiento);
        return diasRestantes >= 0 && diasRestantes <= 7;
    }

    public void setStockActual(double stockActual) { this.stockActual = stockActual; }
    public void setFechaVencimiento(LocalDate fechaVencimiento) { this.fechaVencimiento = fechaVencimiento; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public void setStockMinimo(double stockMinimo) { this.stockMinimo = stockMinimo; }
    public void setStockMaximo(double stockMaximo) { this.stockMaximo = stockMaximo; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    @Override
    public String toString() {
        return nombre;
    }
}