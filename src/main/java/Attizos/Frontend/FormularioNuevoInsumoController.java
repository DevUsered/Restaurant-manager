package Attizos.Frontend;

import Attizos.Backend.AI.AuditoriaAI;
import Attizos.Backend.AI.AuditoriaLocal;
import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.App;
import Attizos.Backend.Attizos.Insumo;
import Attizos.Backend.Database.ConexionSQLite;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.text.Normalizer;

public class FormularioNuevoInsumoController {
    @FXML private Label lblTopTitle;
    @FXML private Label lblTituloFormulario;
    @FXML private Button btnGuardar;

    @FXML private TextField txtCodigo;
    @FXML private TextField txtNombre;
    @FXML private ComboBox<String> cmbCategoria;
    @FXML private ComboBox<String> cmbUnidad;
    @FXML private TextField txtStockInicial;
    @FXML private TextField txtStockMin;
    @FXML private TextField txtStockMax;
    @FXML private DatePicker dpVencimiento;
    @FXML private AnchorPane rootPane;
    @FXML private HBox topBar;
    @FXML private CheckBox chkNoCaduca;

    private double xOffset = 0;
    private double yOffset = 0;
    private Insumo insumoEnEdicion = null;
    @FXML
    public void initialize() {
        UtilidadesUI.formatearDatePicker(dpVencimiento);
        topBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });
        dpVencimiento.setDisable(true);
        if (chkNoCaduca != null) chkNoCaduca.setDisable(true);

        txtStockInicial.textProperty().addListener((obs, oldVal, newVal) -> {
            try {
                double stock = Double.parseDouble(newVal.replace(",", "."));
                boolean tieneStock = stock > 0;

                if (chkNoCaduca != null) chkNoCaduca.setDisable(!tieneStock);

                if (chkNoCaduca != null && chkNoCaduca.isSelected()) {
                    dpVencimiento.setDisable(true);
                } else {
                    dpVencimiento.setDisable(!tieneStock);
                }

                if (!tieneStock) {
                    dpVencimiento.setValue(null);
                    if (chkNoCaduca != null) chkNoCaduca.setSelected(false);
                }
            } catch (NumberFormatException e) {
                dpVencimiento.setDisable(true);
                if (chkNoCaduca != null) {
                    chkNoCaduca.setDisable(true);
                    chkNoCaduca.setSelected(false);
                }
            }
        });

        if (chkNoCaduca != null) {
            chkNoCaduca.setOnAction(e -> {
                if (chkNoCaduca.isSelected()) {
                    dpVencimiento.setValue(LocalDate.of(2099, 12, 31));
                    dpVencimiento.setDisable(true);
                } else {
                    // Devolvemos el control al usuario
                    dpVencimiento.setValue(null);
                    dpVencimiento.setDisable(false);
                }
            });
        }

        topBar.setOnMouseDragged(event -> {
            Stage stage = (Stage) rootPane.getScene().getWindow();
            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);
        });
        cmbUnidad.getItems().addAll("g", "kg", "ml", "lt", "und", "paquete", "lb", "oz");
        Set<String> categoriasUnicas = new HashSet<>();
        HashMap<String, Insumo> invetarioDB = App.attizos.getInventario().getInventarioInsumos();
        if (invetarioDB != null) {
            for (Insumo i : invetarioDB.values()) {
                categoriasUnicas.add(i.getCategoria());
            }
        }
        cmbCategoria.setStyle("-fx-background-color: #FDF6E3; -fx-border-color: #DAA520; -fx-border-radius: 5; -fx-background-radius: 5;");
        cmbCategoria.getEditor().setStyle("-fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-color: transparent;");
        cmbCategoria.getItems().addAll(categoriasUnicas);

        saltoConEnter(txtNombre, cmbCategoria);
        saltoConEnter(cmbCategoria, cmbUnidad);
        saltoConEnter(cmbUnidad, txtStockInicial);
        saltoConEnter(txtStockInicial, txtStockMin);
        saltoConEnter(txtStockMin, txtStockMax);
        saltoConEnter(txtStockMax, dpVencimiento);

        dpVencimiento.setOnKeyPressed(event -> {
            if (event.getCode() == javafx.scene.input.KeyCode.ENTER) {
                guardarNuevoInsumo(new ActionEvent(dpVencimiento, dpVencimiento));
            }
        });
        txtCodigo.setText(generarCodigoAutomatico());
        javafx.application.Platform.runLater(() -> txtNombre.requestFocus());

    }
    public void cargarInsumoParaEdicion(Insumo insumo) {
        if (insumo == null) return;
        this.insumoEnEdicion = insumo;

        if (lblTopTitle != null) lblTopTitle.setText("Editar Insumo");
        if (lblTituloFormulario != null) lblTituloFormulario.setText("✏ Editar Insumo");
        if (btnGuardar != null) {
            btnGuardar.setText("💾 GUARDAR CAMBIOS");
            btnGuardar.setStyle("-fx-background-color: linear-gradient(to right, #f6d365, #fda085); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        }

        txtCodigo.setText(insumo.getCodigo());
        txtCodigo.setDisable(true);

        txtNombre.setText(insumo.getNombre());
        cmbCategoria.getEditor().setText(insumo.getCategoria() != null ? insumo.getCategoria() : "");

        String uni = insumo.getUnidad() != null ? insumo.getUnidad() : "";
        if (!uni.isEmpty() && !cmbUnidad.getItems().contains(uni)) {
            cmbUnidad.getItems().add(uni);
        }
        cmbUnidad.setValue(uni);
        cmbUnidad.setDisable(true);

        // El stock actual y vencimientos se controlan por lotes FEFO
        txtStockInicial.setText(String.format("%.2f (por lotes)", insumo.getStockActual()));
        txtStockInicial.setDisable(true);

        txtStockMin.setText(formatearNumeroLimpio(insumo.getStockMinimo()));
        txtStockMax.setText(formatearNumeroLimpio(insumo.getStockMaximo()));

        dpVencimiento.setValue(insumo.getFechaVencimiento());
        dpVencimiento.setDisable(true);
        if (chkNoCaduca != null) {
            chkNoCaduca.setSelected(insumo.getFechaVencimiento() != null && insumo.getFechaVencimiento().getYear() >= 2099);
            chkNoCaduca.setDisable(true);
        }

        javafx.application.Platform.runLater(() -> {
            txtNombre.requestFocus();
            txtNombre.selectAll();
        });
    }

    private String formatearNumeroLimpio(double val) {
        return (val == Math.floor(val)) ? String.valueOf((long) val) : String.valueOf(val);
    }

    @FXML
    void guardarNuevoInsumo(ActionEvent event) {
        if (insumoEnEdicion != null) {
            guardarEdicionInsumo(event);
            return;
        }

        try {
            String cod = txtCodigo.getText().trim();
            String nombre = txtNombre.getText().trim();
            String categoria = cmbCategoria.getEditor().getText().trim();
            String unidad = cmbUnidad.getValue() != null ? cmbUnidad.getValue() : "";

            if (cod.isEmpty() || nombre.isEmpty() || unidad.isEmpty()) {
                mostrarError("Por favor, llene al menos Código, Nombre y Unidad.");
                return;
            }
            if (!categoria.isEmpty()) {
                categoria = resolverCategoriaInteligente(categoria);
                cmbCategoria.getEditor().setText(categoria);
            }

            HashMap<String, Insumo> inventarioActual = App.attizos.getInventario().getInventarioInsumos();
            if (inventarioActual.containsKey(cod)) {
                mostrarError("El código '" + cod + "' ya está registrado en el inventario.");
                return;
            }
            for (Insumo i : inventarioActual.values()) {
                if (i.getNombre().equalsIgnoreCase(nombre)) {
                    mostrarError("Ya existe un insumo registrado con el nombre '" + nombre + "' (Código: " + i.getCodigo() + ").");
                    return;
                }
            }

            double inicial = txtStockInicial.getText().isEmpty() ? 0 : Double.parseDouble(txtStockInicial.getText().replace(",", "."));
            double min = txtStockMin.getText().isEmpty() ? 0 : Double.parseDouble(txtStockMin.getText().replace(",", "."));
            double max = txtStockMax.getText().isEmpty() ? 0 : Double.parseDouble(txtStockMax.getText().replace(",", "."));
            if (inicial < 0) {
                mostrarError("El stock inicial no puede ser negativo.");
                return;
            }
            if (min < 0 || max < 0) {
                mostrarError("El stock no puede ser negativo.");
                return;
            }
            if (min > max) {
                mostrarError("El stock mínimo no puede ser mayor que el stock máximo.");
                return;
            }
            LocalDate vencimientoTemp = dpVencimiento.getValue();
            if (inicial <= 0) {
                vencimientoTemp = LocalDate.of(2099, 12, 31);
            } else if (vencimientoTemp == null) {
                mostrarError("Por favor, seleccione o ingrese la fecha de vencimiento.");
                return;
            }
            if (vencimientoTemp.isBefore(LocalDate.now())) {
                mostrarError("No se puede agregar un insumo vencido.");
                return;
            }
            final LocalDate vencimientoFinal = vencimientoTemp;
            final String categoriaFinal = categoria;
            long diasFaltantes = ChronoUnit.DAYS.between(LocalDate.now(), vencimientoFinal);
            String veredictoLocal = AuditoriaLocal.auditarCreacion(nombre, categoriaFinal, unidad, min, max, diasFaltantes);
            if (veredictoLocal.startsWith("ALERTA:")) {
                boolean forzarGuardado = AlertaPersonalizada.mostrarConfirmacion(
                        "Auditoría Local: Catálogo",
                        veredictoLocal + "\n\n¿Deseas ignorar la advertencia y crear el insumo en el catálogo?"
                );
                if (!forzarGuardado) {
                    return;
                }
            }

            if (inicial > 0) {
                DialogoPersonalizado.mostrarDialogo(
                        "Costo del stock inicial",
                        "Registro de Gasto: " + inicial + " " + unidad + " de " + nombre,
                        "Ingrese el costo total pagado en Bs:",
                        "0.00"
                ).ifPresent(costoStr -> {
                    try {
                        double costo = Double.parseDouble(costoStr.replace(",", "."));
                        if (costo < 0) {
                            mostrarError("El costo no puede ser negativo.");
                            return;
                        }
                        ejecutarGuardado(cod, nombre, categoriaFinal, unidad, inicial, min, max, vencimientoFinal, costo, event);
                    } catch (NumberFormatException e) {
                        mostrarError("El costo ingresado no es válido.");
                    }
                });
            } else {
                ejecutarGuardado(cod, nombre, categoriaFinal, unidad, inicial, min, max, vencimientoFinal, 0.0, event);
            }
        } catch (NumberFormatException e) {
            mostrarError("Los campos de stock deben ser números válidos (Ej: 1.5).");
        }
    }

    private void guardarEdicionInsumo(ActionEvent event) {
        try {
            String cod = insumoEnEdicion.getCodigo();
            String nombre = txtNombre.getText().trim();
            String categoria = cmbCategoria.getEditor().getText().trim();

            if (nombre.isEmpty()) {
                mostrarError("El nombre del insumo no puede estar vacío.");
                return;
            }
            if (!categoria.isEmpty() && !categoria.equalsIgnoreCase(insumoEnEdicion.getCategoria())) {
                categoria = resolverCategoriaInteligente(categoria);
                cmbCategoria.getEditor().setText(categoria);
            }

            HashMap<String, Insumo> inventarioActual = App.attizos.getInventario().getInventarioInsumos();
            for (Insumo i : inventarioActual.values()) {
                if (!i.getCodigo().equals(cod) && i.getNombre().equalsIgnoreCase(nombre)) {
                    mostrarError("Ya existe otro insumo con el nombre '" + nombre + "' (Código: " + i.getCodigo() + ").");
                    return;
                }
            }

            double min = txtStockMin.getText().trim().isEmpty() ? 0 : Double.parseDouble(txtStockMin.getText().trim().replace(",", "."));
            double max = txtStockMax.getText().trim().isEmpty() ? 0 : Double.parseDouble(txtStockMax.getText().trim().replace(",", "."));

            if (min < 0 || max < 0) {
                mostrarError("Los límites de stock no pueden ser negativos.");
                return;
            }
            if (min > max) {
                mostrarError("El stock mínimo no puede ser mayor que el stock máximo.");
                return;
            }

            insumoEnEdicion.setNombre(nombre);
            insumoEnEdicion.setCategoria(categoria);
            insumoEnEdicion.setStockMinimo(min);
            insumoEnEdicion.setStockMaximo(max);

            if (btnGuardar != null) {
                btnGuardar.setDisable(true);
                btnGuardar.setText("⏳ Guardando...");
            }

            new Thread(() -> {
                boolean actualizado = ApiClient.actualizarInsumoEnServidor(insumoEnEdicion);
                if (actualizado) {
                    App.attizos.getInventario().getInventarioInsumos().put(cod, insumoEnEdicion);
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                    App.registrarAuditoria(operador, "Insumo", nombre, "Edición", insumoEnEdicion.getStockActual(), "Actualización de datos base en catálogo");
                    ConexionSQLite.subirAuditoriaPendiente();
                    ConexionSQLite.sincronizarInsumos();
                }

                javafx.application.Platform.runLater(() -> {
                    if (btnGuardar != null) {
                        btnGuardar.setDisable(false);
                        btnGuardar.setText("💾 GUARDAR CAMBIOS");
                    }
                    if (actualizado) {
                        AlertaPersonalizada.mostrarAlerta("¡Actualizado!", "Los datos de '" + nombre + "' se actualizaron correctamente.", Alert.AlertType.INFORMATION);
                        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
                        stage.close();
                    } else {
                        mostrarError("No se pudo actualizar el insumo en el servidor.");
                    }
                });
            }).start();

        } catch (NumberFormatException e) {
            mostrarError("Los campos de stock mínimo y máximo deben ser números válidos.");
        }
    }

    private String resolverCategoriaInteligente(String catIngresada) {
        String limpia = catIngresada.trim().replaceAll("\\s+", " ");
        String normIngresada = normalizarTexto(limpia);

        for (String existente : cmbCategoria.getItems()) {
            if (existente != null && normalizarTexto(existente).equals(normIngresada)) {
                return existente;
            }
        }
        return limpia.substring(0, 1).toUpperCase() + limpia.substring(1);
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ");
    }


    private void ejecutarGuardado(String cod, String nom, String cat, String uni, double inicial, double min, double max, LocalDate ven,double costo, ActionEvent event) {
        try {
            double multiplicador = 1;
            String unidadFinal = uni;
            switch (uni.toLowerCase()){
                case "kg":
                    multiplicador = 1000;
                    unidadFinal = "g";
                    break;
                case "lt":
                    multiplicador = 1000;
                    unidadFinal = "ml";
                    break;
                case "lb":
                    multiplicador = 453.592;
                    unidadFinal = "g";
                case "oz":
                    multiplicador = 28.3495;
                    unidadFinal = "g";
                    break;
            }
            double stockInicial = inicial * multiplicador;
            double stockMinimo = min * multiplicador;
            double stockMaximo = max * multiplicador;
            Insumo nuevo = new Insumo(cod, nom, cat, unidadFinal, stockInicial, stockMinimo, stockMaximo, ven); // Corrección: Usar unidadFinal y variables de stock calculadas
            boolean guardado = ApiClient.guardarInsumoEnServidor(nuevo, costo);
            if(guardado) {
                if(costo > 0){
                    ApiClient.registrarEgresoEnServidor("Stock Inicial Catálogo: "+nom,costo);
                }
                App.attizos.getInventario().getInventarioInsumos().put(nuevo.getCodigo(), nuevo);

                // Hilo secundario para actualizar SQLite
                new Thread(() -> ConexionSQLite.sincronizarInsumos()).start();

                String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                App.registrarAuditoria(
                        operador,
                        "Insumo",
                        nuevo.getNombre(),
                        "Creación",
                        nuevo.getStockActual(),
                        "Ingreso inicial de nuevo insumo al catálogo"
                );
                new Thread(() ->{
                    ConexionSQLite.subirAuditoriaPendiente();
                    ConexionSQLite.sincronizarInsumos();
                }).start();

                AlertaPersonalizada.mostrarAlerta("¡Éxito!", "El insumo '" + nom + "' se agregó correctamente al catálogo.", Alert.AlertType.INFORMATION);

                Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
                stage.close();
            }else{
                mostrarError("No se pudo guardar el insumo en la Base de Datos. Revise su conexión.");
            }
        } catch (Exception e) {
            mostrarError("Ocurrió un error al intentar guardar: " + e.getMessage());
        }
    }
    private void mostrarError(String msj) {
        AlertaPersonalizada.mostrarAlerta("Datos inválidos", msj, Alert.AlertType.ERROR);
    }

    @FXML
    void cerrarVentana(ActionEvent event) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.close();
    }
    private void saltoConEnter(Node campoAc, Node sigCampo){
        campoAc.setOnKeyPressed(event ->{
            switch (event.getCode()){
                case ENTER:
                    sigCampo.requestFocus();
                    event.consume();
                    break;
                default:
                    break;
            }
        });
    }

    private String generarCodigoAutomatico() {
        return ApiClient.obtenerSiguienteCodigoInsumo();
    }
}