package Attizos.Frontend;

import Attizos.Backend.AI.AuditoriaLocal;
import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.App;
import Attizos.Backend.Attizos.Insumo;
import Attizos.Backend.Database.ConexionSQLite;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class FormularioNuevoInsumoController {
    @FXML private Label lblTopTitle;
    @FXML private Label lblTituloFormulario;
    @FXML private Label lblBadgeCodigo;
    @FXML private Label lblFeedback;
    @FXML private Button btnEditarCodigo;
    @FXML private HBox hboxCodigoManual;
    @FXML private Button btnGuardar;
    @FXML private Button btnGuardarYOtro;

    @FXML private TextField txtCodigo;
    @FXML private TextField txtNombre;
    @FXML private ComboBox<String> cmbCategoria;
    @FXML private ComboBox<String> cmbUnidad;
    @FXML private FlowPane flowUnidades;
    @FXML private Label lblConversionUnidad;

    @FXML private HBox hboxStockInicialYCosto;
    @FXML private Label lblStockInicial;
    @FXML private TextField txtStockInicial;
    @FXML private VBox vboxCostoInicial;
    @FXML private TextField txtCostoInicial;
    @FXML private TextField txtStockMin;
    @FXML private TextField txtStockMax;

    @FXML private VBox vboxCaducidad;
    @FXML private DatePicker dpVencimiento;
    @FXML private HBox hboxFechasRapidas;
    @FXML private CheckBox chkNoCaduca;

    @FXML private AnchorPane rootPane;
    @FXML private HBox topBar;

    @FXML private CheckBox chkEsExtra;
    @FXML private VBox vboxConfigExtra;
    @FXML private TextField txtPrecioExtra;
    @FXML private TextField txtCantidadExtra;
    @FXML private Label lblCantidadExtra;
    @FXML private Label lblNotaUnidadExtra;

    private double xOffset = 0;
    private double yOffset = 0;
    private Insumo insumoEnEdicion = null;
    private volatile boolean guardando = false;

    private final Map<String, Button> chipsUnidad = new LinkedHashMap<>();
    private String unidadActiva = "g";

    private static final String[] UNIDADES_DISPONIBLES = {"g", "kg", "ml", "lt", "und", "paquete", "lb", "oz"};

    @FXML
    public void initialize() {
        UtilidadesUI.formatearDatePicker(dpVencimiento);

        topBar.setOnMousePressed(event -> {
            xOffset = event.getSceneX();
            yOffset = event.getSceneY();
        });
        topBar.setOnMouseDragged(event -> {
            Stage stage = (Stage) rootPane.getScene().getWindow();
            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);
        });

        cmbUnidad.getItems().addAll(UNIDADES_DISPONIBLES);
        construirChipsUnidad();
        seleccionarUnidad("g");

        if (txtCodigo != null) {
            txtCodigo.textProperty().addListener((obs, oldV, newV) -> {
                if (lblBadgeCodigo != null && newV != null && !newV.trim().isEmpty()) {
                    lblBadgeCodigo.setText(newV.trim());
                }
            });
        }

        if (txtCostoInicial != null) {
            txtCostoInicial.setDisable(true);
        }

        txtStockInicial.textProperty().addListener((obs, oldVal, newVal) -> {
            if (insumoEnEdicion != null) return;
            boolean tieneStock = parsearDoubleSeguro(newVal) > 0;
            if (txtCostoInicial != null) {
                txtCostoInicial.setDisable(!tieneStock);
                if (!tieneStock) txtCostoInicial.clear();
            }
            actualizarEstadoCaducidad();
        });

        if (chkNoCaduca != null) {
            chkNoCaduca.selectedProperty().addListener((obs, oldVal, noCaduca) -> {
                if (insumoEnEdicion != null) return;
                if (noCaduca) {
                    dpVencimiento.setValue(LocalDate.of(2099, 12, 31));
                } else if (dpVencimiento.getValue() != null && dpVencimiento.getValue().getYear() >= 2099) {
                    dpVencimiento.setValue(null);
                }
                actualizarEstadoCaducidad();
            });
        }

        if (chkEsExtra != null) {
            chkEsExtra.selectedProperty().addListener((obs, oldVal, isSelected) -> actualizarVisibilidadExtras(isSelected));
        }

        cargarCategoriasDisponibles();
        cmbCategoria.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DDDDDD; -fx-border-radius: 6;");
        cmbCategoria.getEditor().setStyle("-fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-color: transparent;");

        configurarNavegacionTeclado();
        actualizarEstadoCaducidad();
        cargarSiguienteCodigoAsync();

        Platform.runLater(() -> {
            txtNombre.requestFocus();
            if (rootPane.getScene() != null) {
                rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                    if (e.getCode() == KeyCode.ESCAPE) {
                        cerrarVentana(null);
                        e.consume();
                    } else if (e.getCode() == KeyCode.ENTER && e.isControlDown()) {
                        guardarNuevoInsumo(null);
                        e.consume();
                    }
                });
            }
        });
    }

    private void construirChipsUnidad() {
        if (flowUnidades == null) return;
        flowUnidades.getChildren().clear();
        chipsUnidad.clear();

        for (String uni : UNIDADES_DISPONIBLES) {
            String etiqueta = uni.equals("paquete") ? "paq" : uni;
            Button chip = new Button(etiqueta);
            chip.setMinWidth(44);
            chip.setOnAction(e -> {
                if (insumoEnEdicion == null) {
                    seleccionarUnidad(uni);
                }
            });
            chipsUnidad.put(uni, chip);
            flowUnidades.getChildren().add(chip);
        }
    }

    private void seleccionarUnidad(String uni) {
        if (uni == null || uni.trim().isEmpty()) return;
        this.unidadActiva = uni.trim();
        if (!cmbUnidad.getItems().contains(this.unidadActiva)) {
            cmbUnidad.getItems().add(this.unidadActiva);
        }
        cmbUnidad.setValue(this.unidadActiva);

        for (Map.Entry<String, Button> entry : chipsUnidad.entrySet()) {
            boolean activo = entry.getKey().equalsIgnoreCase(this.unidadActiva);
            entry.getValue().setStyle(activo
                    ? "-fx-background-color: #111111; -fx-text-fill: #FFC107; -fx-font-weight: bold; -fx-font-size: 12px; -fx-background-radius: 14; -fx-padding: 4 11; -fx-cursor: hand;"
                    : "-fx-background-color: #FFFFFF; -fx-border-color: #D5CCB3; -fx-border-radius: 14; -fx-background-radius: 14; -fx-text-fill: #333333; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 4 11; -fx-cursor: hand;");
        }

        String base = obtenerUnidadBaseAlmacenada(this.unidadActiva);
        if (lblConversionUnidad != null) {
            if (!base.equalsIgnoreCase(this.unidadActiva)) {
                lblConversionUnidad.setText("Se guardará en " + base);
            } else {
                lblConversionUnidad.setText("");
            }
        }
        if (lblStockInicial != null && insumoEnEdicion == null) {
            lblStockInicial.setText("Stock Inicial (" + this.unidadActiva + ")");
        }
        actualizarEtiquetaUnidadExtra(this.unidadActiva);
    }

    private void cargarCategoriasDisponibles() {
        Set<String> categoriasUnicas = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        HashMap<String, Insumo> inventarioDB = App.attizos.getInventario().getInventarioInsumos();
        if (inventarioDB != null) {
            for (Insumo i : inventarioDB.values()) {
                if (i.getCategoria() != null && !i.getCategoria().trim().isEmpty()) {
                    categoriasUnicas.add(i.getCategoria().trim());
                }
            }
        }
        cmbCategoria.getItems().setAll(categoriasUnicas);
    }

    private void cargarSiguienteCodigoAsync() {
        if (lblBadgeCodigo != null) lblBadgeCodigo.setText("...");
        new Thread(() -> {
            String siguiente = ApiClient.obtenerSiguienteCodigoInsumo();
            Platform.runLater(() -> {
                if (insumoEnEdicion == null) {
                    txtCodigo.setText(siguiente);
                    if (lblBadgeCodigo != null) lblBadgeCodigo.setText(siguiente);
                }
            });
        }).start();
    }

    private void configurarNavegacionTeclado() {
        saltoConEnter(txtNombre, cmbCategoria);
        saltoConEnter(cmbCategoria, txtStockInicial);
        txtStockInicial.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                if (txtCostoInicial != null && !txtCostoInicial.isDisable()) {
                    txtCostoInicial.requestFocus();
                } else {
                    txtStockMin.requestFocus();
                }
                e.consume();
            }
        });
        if (txtCostoInicial != null) saltoConEnter(txtCostoInicial, txtStockMin);
        saltoConEnter(txtStockMin, txtStockMax);
        txtStockMax.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                if (chkEsExtra != null && chkEsExtra.isSelected() && txtPrecioExtra != null) {
                    txtPrecioExtra.requestFocus();
                } else if (!dpVencimiento.isDisable()) {
                    dpVencimiento.requestFocus();
                } else {
                    guardarNuevoInsumo(null);
                }
                e.consume();
            }
        });
        if (txtPrecioExtra != null && txtCantidadExtra != null) {
            saltoConEnter(txtPrecioExtra, txtCantidadExtra);
            txtCantidadExtra.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    guardarNuevoInsumo(null);
                    e.consume();
                }
            });
        }
        dpVencimiento.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                guardarNuevoInsumo(null);
                e.consume();
            }
        });
    }

    private void actualizarEstadoCaducidad() {
        if (insumoEnEdicion != null) return;
        boolean noCaduca = chkNoCaduca != null && chkNoCaduca.isSelected();
        dpVencimiento.setDisable(noCaduca);
        if (hboxFechasRapidas != null) {
            hboxFechasRapidas.setVisible(!noCaduca);
            hboxFechasRapidas.setManaged(!noCaduca);
        }
        redimensionarVentana();
    }

    private void actualizarVisibilidadExtras(boolean activo) {
        if (vboxConfigExtra != null) {
            vboxConfigExtra.setVisible(activo);
            vboxConfigExtra.setManaged(activo);
        }
        if (activo) {
            actualizarEtiquetaUnidadExtra(unidadActiva);
            if (txtPrecioExtra != null && txtPrecioExtra.getText().trim().isEmpty()) {
                Platform.runLater(() -> txtPrecioExtra.requestFocus());
            }
        }
        redimensionarVentana();
    }

    private void redimensionarVentana() {
        Platform.runLater(() -> {
            if (rootPane != null && rootPane.getScene() != null && rootPane.getScene().getWindow() instanceof Stage s) {
                s.sizeToScene();
            }
        });
    }

    @FXML
    void toggleEditarCodigo(ActionEvent event) {
        if (insumoEnEdicion != null || hboxCodigoManual == null) return;
        boolean mostrar = !hboxCodigoManual.isVisible();
        hboxCodigoManual.setVisible(mostrar);
        hboxCodigoManual.setManaged(mostrar);
        if (mostrar) {
            txtCodigo.requestFocus();
            txtCodigo.selectAll();
        }
        redimensionarVentana();
    }

    @FXML void sumar7Dias(ActionEvent e)  { aplicarFechaRapida(LocalDate.now().plusDays(7)); }
    @FXML void sumar15Dias(ActionEvent e) { aplicarFechaRapida(LocalDate.now().plusDays(15)); }
    @FXML void sumar1Mes(ActionEvent e)   { aplicarFechaRapida(LocalDate.now().plusMonths(1)); }
    @FXML void sumar3Meses(ActionEvent e) { aplicarFechaRapida(LocalDate.now().plusMonths(3)); }
    @FXML void sumar6Meses(ActionEvent e) { aplicarFechaRapida(LocalDate.now().plusMonths(6)); }
    @FXML void sumar1Anio(ActionEvent e)  { aplicarFechaRapida(LocalDate.now().plusYears(1)); }

    private void aplicarFechaRapida(LocalDate fecha) {
        if (chkNoCaduca != null && chkNoCaduca.isSelected()) {
            chkNoCaduca.setSelected(false);
        }
        dpVencimiento.setValue(fecha);
    }

    private String obtenerUnidadBaseAlmacenada(String unidadSeleccionada) {
        if (unidadSeleccionada == null || unidadSeleccionada.trim().isEmpty()) return "";
        return switch (unidadSeleccionada.trim().toLowerCase()) {
            case "kg", "lb", "oz" -> "g";
            case "lt" -> "ml";
            default -> unidadSeleccionada.trim();
        };
    }

    private void actualizarEtiquetaUnidadExtra(String unidadSeleccionada) {
        String base = obtenerUnidadBaseAlmacenada(unidadSeleccionada);
        if (lblCantidadExtra != null) {
            lblCantidadExtra.setText(base.isEmpty() ? "Cant. por extra" : "Cant. por extra (" + base + ")");
        }
        if (txtCantidadExtra != null) {
            txtCantidadExtra.setPromptText(base.isEmpty() ? "Ej: 30" : "Ej: 30 (" + base + ")");
        }
        if (lblNotaUnidadExtra != null) {
            if (!base.isEmpty() && unidadSeleccionada != null && !base.equalsIgnoreCase(unidadSeleccionada.trim())) {
                lblNotaUnidadExtra.setText("ℹ️ Se almacena en '" + base + "'. Ingrese la porción por extra en " + base + ".");
            } else {
                lblNotaUnidadExtra.setText("ℹ️ Se descontará automáticamente al confirmar cada venta.");
            }
        }
    }

    public void cargarInsumoParaEdicion(Insumo insumo) {
        if (insumo == null) return;
        this.insumoEnEdicion = insumo;

        if (lblTopTitle != null) lblTopTitle.setText("Editar Insumo");
        if (lblTituloFormulario != null) lblTituloFormulario.setText("✏ Editar Insumo");
        if (lblBadgeCodigo != null) lblBadgeCodigo.setText(insumo.getCodigo());
        if (btnEditarCodigo != null) { btnEditarCodigo.setVisible(false); btnEditarCodigo.setManaged(false); }
        if (hboxCodigoManual != null) { hboxCodigoManual.setVisible(false); hboxCodigoManual.setManaged(false); }

        if (btnGuardarYOtro != null) {
            btnGuardarYOtro.setVisible(false);
            btnGuardarYOtro.setManaged(false);
        }
        if (btnGuardar != null) {
            btnGuardar.setText("💾 GUARDAR CAMBIOS");
            btnGuardar.setStyle("-fx-background-color: linear-gradient(to right, #f6d365, #fda085); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-font-size: 13px; -fx-background-radius: 8; -fx-cursor: hand;");
        }

        txtCodigo.setText(insumo.getCodigo());
        txtCodigo.setDisable(true);

        txtNombre.setText(insumo.getNombre());
        cmbCategoria.getEditor().setText(insumo.getCategoria() != null ? insumo.getCategoria() : "");

        String uni = insumo.getUnidad() != null ? insumo.getUnidad() : "g";
        if (!chipsUnidad.containsKey(uni) && flowUnidades != null) {
            Button extraChip = new Button(uni);
            extraChip.setMinWidth(44);
            chipsUnidad.put(uni, extraChip);
            flowUnidades.getChildren().add(extraChip);
        }
        seleccionarUnidad(uni);
        if (flowUnidades != null) {
            flowUnidades.setDisable(true);
            flowUnidades.setOpacity(0.7);
        }

        if (lblStockInicial != null) lblStockInicial.setText("Stock actual (por lotes)");
        txtStockInicial.setText(String.format("%.2f %s", insumo.getStockActual(), uni));
        txtStockInicial.setDisable(true);
        if (vboxCostoInicial != null) {
            vboxCostoInicial.setVisible(false);
            vboxCostoInicial.setManaged(false);
        }

        txtStockMin.setText(formatearNumeroLimpio(insumo.getStockMinimo()));
        txtStockMax.setText(formatearNumeroLimpio(insumo.getStockMaximo()));

        dpVencimiento.setValue(insumo.getFechaVencimiento());
        dpVencimiento.setDisable(true);
        if (chkNoCaduca != null) {
            chkNoCaduca.setSelected(insumo.getFechaVencimiento() != null && insumo.getFechaVencimiento().getYear() >= 2099);
            chkNoCaduca.setDisable(true);
        }
        if (hboxFechasRapidas != null) {
            hboxFechasRapidas.setVisible(false);
            hboxFechasRapidas.setManaged(false);
        }

        if (chkEsExtra != null) {
            chkEsExtra.setSelected(insumo.isEsExtra());
            if (insumo.isEsExtra()) {
                if (txtPrecioExtra != null) txtPrecioExtra.setText(formatearNumeroLimpio(insumo.getPrecioExtra()));
                if (txtCantidadExtra != null) txtCantidadExtra.setText(formatearNumeroLimpio(insumo.getCantidadExtra()));
            } else {
                if (txtPrecioExtra != null) txtPrecioExtra.clear();
                if (txtCantidadExtra != null) txtCantidadExtra.clear();
            }
            actualizarVisibilidadExtras(insumo.isEsExtra());
        }
        actualizarEtiquetaUnidadExtra(uni);
        redimensionarVentana();

        Platform.runLater(() -> {
            txtNombre.requestFocus();
            txtNombre.selectAll();
        });
    }

    private String formatearNumeroLimpio(double val) {
        return (val == Math.floor(val)) ? String.valueOf((long) val) : String.valueOf(val);
    }

    private double parsearDoubleSeguro(String texto) {
        if (texto == null || texto.trim().isEmpty()) return 0.0;
        try {
            return Double.parseDouble(texto.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private double[] validarYLeerDatosExtra() {
        boolean esExtra = chkEsExtra != null && chkEsExtra.isSelected();
        if (!esExtra) {
            return new double[]{0.0, 0.0, 0.0};
        }
        String precioStr = (txtPrecioExtra != null && txtPrecioExtra.getText() != null) ? txtPrecioExtra.getText().trim() : "";
        String cantStr = (txtCantidadExtra != null && txtCantidadExtra.getText() != null) ? txtCantidadExtra.getText().trim() : "";

        if (precioStr.isEmpty() || cantStr.isEmpty()) {
            mostrarError("Si el insumo está disponible como extra, debe ingresar el precio y la cantidad aproximada por extra.");
            return null;
        }
        try {
            double precioExtra = Double.parseDouble(precioStr.replace(",", "."));
            double cantidadExtra = Double.parseDouble(cantStr.replace(",", "."));
            if (precioExtra < 0) {
                mostrarError("El precio del extra no puede ser negativo.");
                return null;
            }
            if (cantidadExtra <= 0) {
                mostrarError("La cantidad aproximada por extra debe ser mayor a 0.");
                return null;
            }
            return new double[]{1.0, precioExtra, cantidadExtra};
        } catch (NumberFormatException e) {
            mostrarError("El precio y la cantidad del extra deben ser números válidos.");
            return null;
        }
    }

    @FXML
    void guardarYCrearOtro(ActionEvent event) {
        procesarGuardadoNuevo(false);
    }

    @FXML
    void guardarNuevoInsumo(ActionEvent event) {
        if (insumoEnEdicion != null) {
            guardarEdicionInsumo(event);
            return;
        }
        procesarGuardadoNuevo(true);
    }

    private void procesarGuardadoNuevo(boolean cerrarAlTerminar) {
        if (guardando) return;
        try {
            String cod = txtCodigo.getText() != null ? txtCodigo.getText().trim() : "";
            String nombre = txtNombre.getText() != null ? txtNombre.getText().trim() : "";
            String categoria = cmbCategoria.getEditor().getText() != null ? cmbCategoria.getEditor().getText().trim() : "";
            String unidad = unidadActiva != null ? unidadActiva.trim() : "";

            if (cod.isEmpty() || nombre.isEmpty() || unidad.isEmpty()) {
                mostrarError("Por favor, ingrese el Nombre y seleccione una Unidad de medida.");
                return;
            }

            double[] datosExtra = validarYLeerDatosExtra();
            if (datosExtra == null) return;
            boolean esExtra = datosExtra[0] > 0.5;
            double precioExtra = datosExtra[1];
            double cantidadExtra = datosExtra[2];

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

            double inicial = txtStockInicial.getText().trim().isEmpty() ? 0 : Double.parseDouble(txtStockInicial.getText().trim().replace(",", "."));
            double min = txtStockMin.getText().trim().isEmpty() ? 0 : Double.parseDouble(txtStockMin.getText().trim().replace(",", "."));
            double max = txtStockMax.getText().trim().isEmpty() ? 0 : Double.parseDouble(txtStockMax.getText().trim().replace(",", "."));
            double costo = (inicial > 0 && txtCostoInicial != null && !txtCostoInicial.getText().trim().isEmpty())
                    ? Double.parseDouble(txtCostoInicial.getText().trim().replace(",", "."))
                    : 0.0;

            if (inicial < 0 || min < 0 || max < 0 || costo < 0) {
                mostrarError("Los valores de stock y costo no pueden ser negativos.");
                return;
            }
            if (max > 0 && min > max) {
                mostrarError("El stock mínimo no puede ser mayor que el stock máximo.");
                return;
            }

            boolean noCaduca = chkNoCaduca != null && chkNoCaduca.isSelected();
            LocalDate vencimientoTemp = noCaduca ? LocalDate.of(2099, 12, 31) : dpVencimiento.getValue();

            if (!noCaduca && inicial <= 0 && vencimientoTemp == null) {
                vencimientoTemp = LocalDate.of(2099, 12, 31);
            } else if (!noCaduca && inicial > 0 && vencimientoTemp == null) {
                mostrarError("Seleccione una fecha de caducidad (use los botones rápidos +15d, +1m...) o marque 'No caduca'.");
                return;
            }
            if (vencimientoTemp.isBefore(LocalDate.now())) {
                mostrarError("No se puede agregar un insumo con fecha vencida.");
                return;
            }

            long diasFaltantes = ChronoUnit.DAYS.between(LocalDate.now(), vencimientoTemp);
            String veredictoLocal = AuditoriaLocal.auditarCreacion(nombre, categoria, unidad, min, max, diasFaltantes);
            if (veredictoLocal.startsWith("ALERTA:")) {
                boolean forzarGuardado = AlertaPersonalizada.mostrarConfirmacion(
                        "Auditoría Local: Catálogo",
                        veredictoLocal + "\n\n¿Deseas ignorar la advertencia y crear el insumo en el catálogo?"
                );
                if (!forzarGuardado) return;
            }

            ejecutarGuardadoAsync(cod, nombre, categoria, unidad, inicial, min, max, vencimientoTemp, costo, esExtra, precioExtra, cantidadExtra, cerrarAlTerminar);
        } catch (NumberFormatException e) {
            mostrarError("Los campos de stock y costo deben ser números válidos (Ej: 1.5).");
        }
    }

    private void ejecutarGuardadoAsync(String cod, String nom, String cat, String uni, double inicial, double min, double max,
                                       LocalDate ven, double costo, boolean esExtra, double precioExtra, double cantidadExtra,
                                       boolean cerrarAlTerminar) {
        double multiplicador = 1;
        String unidadFinal = uni;
        switch (uni.toLowerCase()) {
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
                break;
            case "oz":
                multiplicador = 28.3495;
                unidadFinal = "g";
                break;
        }
        double stockInicial = inicial * multiplicador;
        double stockMinimo = min * multiplicador;
        double stockMaximo = max * multiplicador;

        Insumo nuevo = new Insumo(cod, nom, cat, unidadFinal, stockInicial, stockMinimo, stockMaximo, ven);
        nuevo.setEsExtra(esExtra);
        nuevo.setPrecioExtra(esExtra ? precioExtra : 0.0);
        nuevo.setCantidadExtra(esExtra ? cantidadExtra : 0.0);

        setEstadoGuardando(true);

        new Thread(() -> {
            boolean guardado = ApiClient.guardarInsumoEnServidor(nuevo, costo);
            if (guardado) {
                if (costo > 0) {
                    ApiClient.registrarEgresoEnServidor("Stock Inicial Catálogo: " + nom, costo);
                }
                App.attizos.getInventario().getInventarioInsumos().put(nuevo.getCodigo(), nuevo);

                String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                App.registrarAuditoria(
                        operador,
                        "Insumo",
                        nuevo.getNombre(),
                        "Creación",
                        nuevo.getStockActual(),
                        "Ingreso inicial de nuevo insumo al catálogo"
                );
                ConexionSQLite.subirAuditoriaPendiente();
                ConexionSQLite.sincronizarInsumos();
            }

            Platform.runLater(() -> {
                setEstadoGuardando(false);
                if (guardado) {
                    if (cerrarAlTerminar) {
                        AlertaPersonalizada.mostrarAlerta("¡Éxito!", "El insumo '" + nom + "' se agregó correctamente al catálogo.", Alert.AlertType.INFORMATION);
                        cerrarVentana(null);
                    } else {
                        cargarCategoriasDisponibles();
                        limpiarParaSiguiente(nom, cod, cat);
                    }
                } else {
                    mostrarError("No se pudo guardar el insumo en la Base de Datos. Revise su conexión.");
                }
            });
        }).start();
    }

    private void limpiarParaSiguiente(String nombreGuardado, String codigoGuardado, String ultimaCategoria) {
        if (lblFeedback != null) {
            lblFeedback.setText("✅ " + nombreGuardado + " (" + codigoGuardado + ")");
            lblFeedback.setVisible(true);
            lblFeedback.setManaged(true);
        }

        txtNombre.clear();
        if (ultimaCategoria != null && !ultimaCategoria.isEmpty()) {
            cmbCategoria.getEditor().setText(ultimaCategoria);
        }
        txtStockInicial.clear();
        if (txtCostoInicial != null) {
            txtCostoInicial.clear();
            txtCostoInicial.setDisable(true);
        }
        txtStockMin.clear();
        txtStockMax.clear();
        if (chkNoCaduca != null && !chkNoCaduca.isSelected()) {
            dpVencimiento.setValue(null);
        }
        if (chkEsExtra != null) {
            chkEsExtra.setSelected(false);
        }
        if (txtPrecioExtra != null) txtPrecioExtra.clear();
        if (txtCantidadExtra != null) txtCantidadExtra.clear();

        cargarSiguienteCodigoAsync();
        Platform.runLater(() -> txtNombre.requestFocus());
    }

    private void setEstadoGuardando(boolean ocupado) {
        this.guardando = ocupado;
        if (btnGuardar != null) {
            btnGuardar.setDisable(ocupado);
            if (insumoEnEdicion == null) {
                btnGuardar.setText(ocupado ? "⏳ Guardando..." : "💾 Guardar y cerrar");
            } else {
                btnGuardar.setText(ocupado ? "⏳ Guardando..." : "💾 GUARDAR CAMBIOS");
            }
        }
        if (btnGuardarYOtro != null) {
            btnGuardarYOtro.setDisable(ocupado);
        }
    }

    private void guardarEdicionInsumo(ActionEvent event) {
        if (guardando) return;
        try {
            String cod = insumoEnEdicion.getCodigo();
            String nombre = txtNombre.getText().trim();
            String categoria = cmbCategoria.getEditor().getText().trim();

            if (nombre.isEmpty()) {
                mostrarError("El nombre del insumo no puede estar vacío.");
                return;
            }

            double[] datosExtra = validarYLeerDatosExtra();
            if (datosExtra == null) return;
            boolean esExtra = datosExtra[0] > 0.5;
            double precioExtra = datosExtra[1];
            double cantidadExtra = datosExtra[2];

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
            if (max > 0 && min > max) {
                mostrarError("El stock mínimo no puede ser mayor que el stock máximo.");
                return;
            }

            insumoEnEdicion.setNombre(nombre);
            insumoEnEdicion.setCategoria(categoria);
            insumoEnEdicion.setStockMinimo(min);
            insumoEnEdicion.setStockMaximo(max);
            insumoEnEdicion.setEsExtra(esExtra);
            insumoEnEdicion.setPrecioExtra(esExtra ? precioExtra : 0.0);
            insumoEnEdicion.setCantidadExtra(esExtra ? cantidadExtra : 0.0);

            setEstadoGuardando(true);

            new Thread(() -> {
                boolean actualizado = ApiClient.actualizarInsumoEnServidor(insumoEnEdicion);
                if (actualizado) {
                    App.attizos.getInventario().getInventarioInsumos().put(cod, insumoEnEdicion);
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                    String detalleExtra = esExtra
                            ? " | Extra: Bs. " + String.format("%.2f", precioExtra) + " (" + cantidadExtra + " " + insumoEnEdicion.getUnidad() + ")"
                            : " | Extra: No";
                    App.registrarAuditoria(operador, "Insumo", nombre, "Edición", insumoEnEdicion.getStockActual(), "Actualización de datos base en catálogo" + detalleExtra);
                    ConexionSQLite.subirAuditoriaPendiente();
                    ConexionSQLite.sincronizarInsumos();
                }

                Platform.runLater(() -> {
                    setEstadoGuardando(false);
                    if (actualizado) {
                        AlertaPersonalizada.mostrarAlerta("¡Actualizado!", "Los datos de '" + nombre + "' se actualizaron correctamente.", Alert.AlertType.INFORMATION);
                        cerrarVentana(null);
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

    private void mostrarError(String msj) {
        AlertaPersonalizada.mostrarAlerta("Datos inválidos", msj, Alert.AlertType.ERROR);
    }

    @FXML
    void cerrarVentana(ActionEvent event) {
        if (rootPane != null && rootPane.getScene() != null && rootPane.getScene().getWindow() instanceof Stage stage) {
            stage.close();
        } else if (event != null && event.getSource() instanceof Node n && n.getScene().getWindow() instanceof Stage stage) {
            stage.close();
        }
    }

    private void saltoConEnter(Node campoAc, Node sigCampo) {
        campoAc.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                sigCampo.requestFocus();
                event.consume();
            }
        });
    }
}