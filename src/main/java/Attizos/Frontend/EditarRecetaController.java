package Attizos.Frontend;

import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.*;
import Attizos.Backend.Database.ConexionSQLite;
import Attizos.Frontend.Network.WebSocketManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public class EditarRecetaController {

    @FXML private AnchorPane rootPane;
    @FXML private Label lblTituloProducto, lblUnidadInsumo, lblRendimientoStock;
    @FXML private ComboBox<Insumo> cmbInsumos;
    @FXML private ComboBox<Producto> cmbCopiarReceta;
    @FXML private HBox hboxAtajosCantidad;
    @FXML private TextField txtCantidad;
    @FXML private TableView<ProductosController.DetalleRecetaUI> tablaReceta;
    @FXML private TableColumn<ProductosController.DetalleRecetaUI, String> colInsumo;
    @FXML private TableColumn<ProductosController.DetalleRecetaUI, Double> colCantidad;
    @FXML private TableColumn<ProductosController.DetalleRecetaUI, Void> colAcciones;
    @FXML private Button btnAgregarIngrediente, btnCancelar, btnGuardar;

    private double xOffset = 0;
    private double yOffset = 0;

    private Producto productoEdicion;
    private ObservableList<ProductosController.DetalleRecetaUI> listaReceta = FXCollections.observableArrayList();
    private ObservableList<Insumo> masterInsumos = FXCollections.observableArrayList();
    private FilteredList<Insumo> filteredInsumos;

    @FXML
    public void initialize() {
        colInsumo.setCellValueFactory(new PropertyValueFactory<>("nombreInsumo"));
        configurarColumnaCantidadEditable();
        configurarColumnaAcciones();
        tablaReceta.setItems(listaReceta);
        listaReceta.addListener((ListChangeListener<ProductosController.DetalleRecetaUI>) c -> actualizarRendimientoStock());

        if (App.attizos.getInventario() != null && App.attizos.getInventario().getInventarioInsumos() != null) {
            masterInsumos.addAll(
                    App.attizos.getInventario().getInventarioInsumos().values().stream()
                            .sorted(Comparator.comparing(Insumo::getNombre, String.CASE_INSENSITIVE_ORDER))
                            .toList()
            );
        }

        filteredInsumos = new FilteredList<>(masterInsumos, p -> true);
        cmbInsumos.setItems(filteredInsumos);
        cmbInsumos.getEditor().setStyle("-fx-text-fill: #444444; -fx-font-weight: bold;");

        cmbInsumos.setCellFactory(lv -> new ListCell<Insumo>() {
            @Override
            protected void updateItem(Insumo item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("-fx-background-color: transparent;");
                } else {
                    setText(formatearInsumo(item));
                    setStyle("-fx-text-fill: #111111; -fx-font-weight: bold;");
                }
            }
        });

        cmbInsumos.setConverter(new StringConverter<Insumo>() {
            @Override
            public String toString(Insumo insumo) {
                return formatearInsumo(insumo);
            }

            @Override
            public Insumo fromString(String texto) {
                if (texto == null || texto.trim().isEmpty()) return null;
                String limpio = texto.trim();
                return masterInsumos.stream()
                        .filter(i -> formatearInsumo(i).equalsIgnoreCase(limpio)
                                || i.getNombre().equalsIgnoreCase(limpio))
                        .findFirst()
                        .orElse(null);
            }
        });

        cmbInsumos.getEditor().textProperty().addListener((obs, oldValue, newValue) -> {
            Insumo seleccionado = cmbInsumos.getSelectionModel().getSelectedItem();
            if (seleccionado != null && formatearInsumo(seleccionado).equals(newValue)) {
                return;
            }

            filteredInsumos.setPredicate(insumo -> {
                if (newValue == null || newValue.isEmpty()) return true;
                String filtro = newValue.toLowerCase();
                return insumo.getNombre().toLowerCase().contains(filtro)
                        || obtenerUnidadLimpia(insumo).toLowerCase().contains(filtro);
            });

            if (newValue != null && !newValue.isEmpty() && !cmbInsumos.isShowing()) {
                cmbInsumos.show();
            }
        });

        cmbInsumos.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            actualizarIndicadorUnidad(newVal);
            actualizarAtajosPorUnidad(newVal);

            if (newVal != null) {
                ProductosController.DetalleRecetaUI yaEnTabla = buscarEnLista(newVal.getCodigo());
                if (yaEnTabla != null) {
                    if (btnAgregarIngrediente != null) btnAgregarIngrediente.setText("🔄 Actualizar");
                    txtCantidad.setText(String.valueOf(yaEnTabla.getCantidad()));
                    txtCantidad.selectAll();
                } else if (btnAgregarIngrediente != null) {
                    btnAgregarIngrediente.setText("➕ Añadir");
                }
            } else if (btnAgregarIngrediente != null) {
                btnAgregarIngrediente.setText("➕ Añadir");
            }
        });

        cmbInsumos.getEditor().setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                if (cmbInsumos.getValue() == null && !filteredInsumos.isEmpty()) {
                    cmbInsumos.getSelectionModel().select(filteredInsumos.get(0));
                }
                txtCantidad.requestFocus();
                event.consume();
            }
        });

        txtCantidad.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                agregarIngrediente(new ActionEvent());
                event.consume();
            }
        });

        configurarMenuContextual();
        if (rootPane != null) {
            rootPane.setOnMousePressed(event -> {
                xOffset = event.getSceneX();
                yOffset = event.getSceneY();
            });
            rootPane.setOnMouseDragged(event -> {
                Stage stage = (Stage) rootPane.getScene().getWindow();
                stage.setX(event.getScreenX() - xOffset);
                stage.setY(event.getScreenY() - yOffset);
            });
        }
        Platform.runLater(() -> cmbInsumos.requestFocus());
    }

    public void inicializarDatos(Producto producto) {
        this.productoEdicion = producto;
        listaReceta.clear();
        lblTituloProducto.setText("Receta de: " + producto.getNombreConTamano());

        if (cmbCopiarReceta != null && App.attizos.getMenu() != null) {
            cmbCopiarReceta.setItems(FXCollections.observableArrayList(
                    App.attizos.getMenu().stream()
                            .filter(p -> p.getId() != producto.getId() && p.tieneReceta())
                            .sorted(Comparator.comparing(Producto::getNombreConTamano, String.CASE_INSENSITIVE_ORDER))
                            .toList()
            ));
        }

        if (producto.getReceta() != null) {
            for (Map.Entry<String, Double> entry : producto.getReceta().getIngredientes().entrySet()) {
                Insumo ins = App.attizos.getInventario().buscarInsumo(entry.getKey());
                if (ins != null) {
                    listaReceta.add(new ProductosController.DetalleRecetaUI(ins, entry.getValue()));
                }
            }
        }
        actualizarRendimientoStock();
    }

    @FXML
    void copiarRecetaDeProducto(ActionEvent event) {
        if (cmbCopiarReceta == null || cmbCopiarReceta.getValue() == null) {
            mostrarAlerta("Selección vacía", "Elige primero un producto de la lista para importar su receta.");
            return;
        }
        Producto fuente = cmbCopiarReceta.getValue();
        if (fuente.getReceta() == null || fuente.getReceta().esVacia()) return;

        listaReceta.clear();
        for (Map.Entry<String, Double> entry : fuente.getReceta().getIngredientes().entrySet()) {
            Insumo ins = App.attizos.getInventario().buscarInsumo(entry.getKey());
            if (ins != null) {
                listaReceta.add(new ProductosController.DetalleRecetaUI(ins, entry.getValue()));
            }
        }
        actualizarRendimientoStock();
    }

    private ProductosController.DetalleRecetaUI buscarEnLista(String codigo) {
        for (ProductosController.DetalleRecetaUI det : listaReceta) {
            if (det.getInsumo().getCodigo().equals(codigo)) return det;
        }
        return null;
    }

    @FXML
    void agregarIngrediente(ActionEvent event) {
        Insumo insumoSel = cmbInsumos.getValue();
        if (insumoSel == null) {
            String texto = cmbInsumos.getEditor().getText();
            insumoSel = cmbInsumos.getConverter().fromString(texto);
        }
        if (insumoSel == null || txtCantidad.getText().trim().isEmpty()) {
            AlertaPersonalizada.mostrarAlerta("Incompleto", "Seleccione un insumo de la lista y coloque su cantidad.", Alert.AlertType.WARNING);
            return;
        }

        try {
            double cant = Double.parseDouble(txtCantidad.getText().trim().replace(",", "."));
            String uni = obtenerUnidadLimpia(insumoSel).toLowerCase();

            if (!validarRangoCantidad(cant, uni)) {
                return;
            }

            ProductosController.DetalleRecetaUI existente = buscarEnLista(insumoSel.getCodigo());
            if (existente != null) {
                existente.setCantidad(cant);
                tablaReceta.refresh();
                actualizarRendimientoStock();
            } else {
                listaReceta.add(new ProductosController.DetalleRecetaUI(insumoSel, cant));
            }

            cmbInsumos.getSelectionModel().clearSelection();
            cmbInsumos.getEditor().clear();
            txtCantidad.clear();
            actualizarIndicadorUnidad(null);
            actualizarAtajosPorUnidad(null);
            Platform.runLater(() -> cmbInsumos.requestFocus());

        } catch (NumberFormatException e) {
            AlertaPersonalizada.mostrarAlerta("Error", "Cantidad inválida.", Alert.AlertType.ERROR);
        }
    }

    @FXML
    void guardarCambios(ActionEvent event) {
        if (listaReceta.isEmpty()) {
            AlertaPersonalizada.mostrarAlerta("Vacío", "La receta no puede estar vacía.", Alert.AlertType.WARNING);
            return;
        }

        Receta nuevaReceta = new Receta();
        for (ProductosController.DetalleRecetaUI det : listaReceta) {
            nuevaReceta.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidad());
        }

        if (btnGuardar != null) {
            btnGuardar.setDisable(true);
            btnGuardar.setText("⏳ Guardando...");
        }

        new Thread(() -> {
            boolean exito = ApiClient.guardarRecetaEnServidor(productoEdicion.getId(), nuevaReceta);

            if (exito) {
                productoEdicion.setReceta(nuevaReceta);
                String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                App.registrarAuditoria(operador, "Receta", productoEdicion.getNombreConTamano(), "Actualización", 0, "Receta modificada vía Modal");
                ConexionSQLite.subirAuditoriaPendiente();
                ConexionSQLite.sincronizarProductos();
                WebSocketManager.notificarCambio("SYNC_CATALOGO");
            }

            Platform.runLater(() -> {
                if (btnGuardar != null) {
                    btnGuardar.setDisable(false);
                    btnGuardar.setText("💾 Guardar Receta");
                }
                if (exito) {
                    cerrarVentana();
                } else {
                    AlertaPersonalizada.mostrarAlerta("Error", "No se pudo guardar en la Base de Datos.", Alert.AlertType.ERROR);
                }
            });
        }).start();
    }

    @FXML
    void cancelar(ActionEvent event) {
        cerrarVentana();
    }

    private void cerrarVentana() {
        Stage stage = (Stage) btnCancelar.getScene().getWindow();
        stage.close();
    }

    private void configurarColumnaCantidadEditable() {
        colCantidad.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getCantidad()));
        colCantidad.setCellFactory(col -> new TableCell<ProductosController.DetalleRecetaUI, Double>() {
            private TextField textField;

            @Override
            public void startEdit() {
                if (!isEmpty()) {
                    super.startEdit();
                    textField = new TextField(formatearNum(getItem()));
                    textField.setPrefWidth(75);
                    textField.setOnKeyPressed(e -> {
                        if (e.getCode() == KeyCode.ENTER) { confirmar(); e.consume(); }
                        else if (e.getCode() == KeyCode.ESCAPE) { cancelEdit(); e.consume(); }
                    });
                    textField.focusedProperty().addListener((o, a, b) -> { if (!b && isEditing()) confirmar(); });
                    setText(null);
                    setGraphic(textField);
                    textField.selectAll();
                    textField.requestFocus();
                }
            }

            @Override
            public void cancelEdit() {
                super.cancelEdit();
                setText(formatearConUnidad(getItem()));
                setGraphic(null);
            }

            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else if (isEditing()) {
                    setText(null);
                    setGraphic(textField);
                } else {
                    setText(formatearConUnidad(item));
                    setGraphic(null);
                    setStyle("-fx-alignment: CENTER; -fx-cursor: hand; -fx-font-weight: bold;");
                }
            }

            private void confirmar() {
                ProductosController.DetalleRecetaUI det = getTableRow() != null ? getTableRow().getItem() : null;
                if (det == null) { cancelEdit(); return; }
                try {
                    double val = Double.parseDouble(textField.getText().trim().replace(",", "."));
                    if (!validarRangoCantidad(val, det.getUnidad().toLowerCase())) { cancelEdit(); return; }
                    det.setCantidad(val);
                    commitEdit(val);
                    tablaReceta.refresh();
                    actualizarRendimientoStock();
                } catch (NumberFormatException ex) {
                    mostrarAlerta("Error", "Ingrese un número válido.");
                    cancelEdit();
                }
            }

            private String formatearConUnidad(Double val) {
                if (val == null) return "";
                ProductosController.DetalleRecetaUI det = getTableRow() != null ? getTableRow().getItem() : null;
                String uni = (det != null) ? det.getUnidad() : "";
                String n = formatearNum(val);
                return uni.isEmpty() ? n : n + " " + uni;
            }

            private String formatearNum(Double val) {
                return (val == Math.floor(val)) ? String.valueOf(val.longValue()) : String.valueOf(val);
            }
        });
        tablaReceta.setEditable(true);
    }

    private void configurarColumnaAcciones() {
        if (colAcciones == null) return;
        colAcciones.setCellFactory(col -> new TableCell<ProductosController.DetalleRecetaUI, Void>() {
            private final Button btnMenos = new Button("-");
            private final Button btnMas = new Button("+");
            private final Button btnEliminar = new Button("🗑");
            private final HBox box = new HBox(5, btnMenos, btnMas, btnEliminar);

            {
                box.setAlignment(Pos.CENTER);
                String base = "-fx-padding: 2 8; -fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 5; -fx-cursor: hand;";
                btnMenos.setStyle(base + "-fx-background-color: #F3F4F6; -fx-text-fill: #111111;");
                btnMas.setStyle(base + "-fx-background-color: #E8F5E9; -fx-text-fill: #218C4E;");
                btnEliminar.setStyle(base + "-fx-background-color: #FFEBEE; -fx-text-fill: #D32F2F;");

                btnMenos.setOnAction(e -> ajustarFila(getIndex(), -1));
                btnMas.setOnAction(e -> ajustarFila(getIndex(), 1));
                btnEliminar.setOnAction(e -> {
                    if (getIndex() >= 0 && getIndex() < listaReceta.size()) {
                        listaReceta.remove(getIndex());
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void ajustarFila(int index, int dir) {
        if (index < 0 || index >= listaReceta.size()) return;
        ProductosController.DetalleRecetaUI det = listaReceta.get(index);
        String uni = det.getUnidad().toLowerCase();
        double paso = (uni.equals("g") || uni.equals("ml")) ? 10.0
                : (uni.equals("kg") || uni.equals("lt")) ? 0.1
                : 1.0;

        double nueva = Math.round((det.getCantidad() + (paso * dir)) * 1000.0) / 1000.0;
        if (nueva < 0.001) return;
        det.setCantidad(nueva);
        tablaReceta.refresh();
        actualizarRendimientoStock();
    }

    private void actualizarAtajosPorUnidad(Insumo insumo) {
        if (hboxAtajosCantidad == null) return;
        hboxAtajosCantidad.getChildren().clear();

        if (insumo == null) {
            hboxAtajosCantidad.setVisible(false);
            hboxAtajosCantidad.setManaged(false);
            return;
        }

        String uni = obtenerUnidadLimpia(insumo).toLowerCase();
        double[] incrementos = (uni.equals("g") || uni.equals("ml")) ? new double[]{25, 50, 100, 250}
                : (uni.equals("kg") || uni.equals("lt")) ? new double[]{0.25, 0.5, 1.0}
                : new double[]{1, 2, 5};

        Label lbl = new Label("Atajos:");
        lbl.setStyle("-fx-text-fill: #7A5C00; -fx-font-size: 11px; -fx-font-weight: bold;");
        hboxAtajosCantidad.getChildren().add(lbl);

        for (double inc : incrementos) {
            String etiqueta = "+" + ((inc == Math.floor(inc)) ? String.valueOf((long) inc) : String.valueOf(inc))
                    + (uni.isEmpty() ? "" : " " + uni);
            Button btn = new Button(etiqueta);
            btn.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DAA520; -fx-border-radius: 12; -fx-background-radius: 12; -fx-text-fill: #7A5C00; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 2 8; -fx-cursor: hand;");
            btn.setOnAction(e -> {
                double actual = 0;
                try {
                    if (!txtCantidad.getText().trim().isEmpty()) {
                        actual = Double.parseDouble(txtCantidad.getText().trim().replace(",", "."));
                    }
                } catch (NumberFormatException ignored) {}
                double suma = Math.round((actual + inc) * 1000.0) / 1000.0;
                txtCantidad.setText((suma == Math.floor(suma)) ? String.valueOf((long) suma) : String.valueOf(suma));
                txtCantidad.requestFocus();
            });
            hboxAtajosCantidad.getChildren().add(btn);
        }

        hboxAtajosCantidad.setVisible(true);
        hboxAtajosCantidad.setManaged(true);
    }

    private void actualizarRendimientoStock() {
        if (lblRendimientoStock == null) return;
        if (listaReceta.isEmpty()) {
            lblRendimientoStock.setText("📊 Rendimiento estimado con stock actual: -");
            return;
        }

        int minPorciones = Integer.MAX_VALUE;
        String insumoLimitante = "";

        for (ProductosController.DetalleRecetaUI det : listaReceta) {
            if (det.getCantidad() <= 0) continue;
            int posibles = (int) Math.floor(det.getInsumo().getStockActual() / det.getCantidad());
            if (posibles < minPorciones) {
                minPorciones = posibles;
                insumoLimitante = det.getNombreInsumo();
            }
        }

        if (minPorciones == Integer.MAX_VALUE) {
            lblRendimientoStock.setText("📊 Rendimiento estimado con stock actual: -");
        } else {
            lblRendimientoStock.setText("📊 Con el stock actual alcanza para preparar: " + minPorciones + " unidades (limitado por " + insumoLimitante + ")");
        }
    }

    private void configurarMenuContextual() {
        ContextMenu contextMenu = new ContextMenu();
        MenuItem itemEliminar = new MenuItem("🗑 Eliminar ingrediente");
        itemEliminar.setOnAction(e -> {
            ProductosController.DetalleRecetaUI sel = tablaReceta.getSelectionModel().getSelectedItem();
            if (sel != null) listaReceta.remove(sel);
        });
        contextMenu.getItems().add(itemEliminar);

        tablaReceta.setRowFactory(tv -> {
            TableRow<ProductosController.DetalleRecetaUI> row = new TableRow<>();
            row.setOnContextMenuRequested(event -> {
                if (!row.isEmpty()) {
                    tablaReceta.getSelectionModel().select(row.getItem());
                    contextMenu.show(row, event.getScreenX(), event.getScreenY());
                } else {
                    contextMenu.hide();
                }
            });
            return row;
        });
    }

    private void actualizarIndicadorUnidad(Insumo insumo) {
        if (insumo == null) {
            txtCantidad.setPromptText("Cant.");
            if (lblUnidadInsumo != null) {
                lblUnidadInsumo.setVisible(false);
                lblUnidadInsumo.setManaged(false);
            }
            return;
        }

        String uni = obtenerUnidadLimpia(insumo);
        txtCantidad.setPromptText(uni.isEmpty() ? "Cant." : "Cant. (" + uni + ")");

        if (lblUnidadInsumo != null) {
            String stockFmt = String.format("%.2f", insumo.getStockActual());
            String texto = uni.isEmpty()
                    ? "📏 Insumo: " + insumo.getNombre() + " (Stock: " + stockFmt + ")"
                    : "📏 Ingrese la cantidad en: " + uni.toUpperCase() + "   (Disponible: " + stockFmt + " " + uni + ")";
            lblUnidadInsumo.setText(texto);
            lblUnidadInsumo.setVisible(true);
            lblUnidadInsumo.setManaged(true);
        }
    }

    private boolean validarRangoCantidad(double cant, String uni) {
        if (cant < 0.001) {
            mostrarAlerta("Error", "La cantidad es demasiado pequeña (Mínimo 0.001).");
            return false;
        }
        if ((uni.equals("kg") || uni.equals("lt")) && cant > 10) {
            mostrarAlerta("Exageración", "No puedes usar más de 10 " + uni + " en una sola porción/plato.");
            return false;
        }
        if ((uni.equals("g") || uni.equals("ml")) && cant > 10000) {
            mostrarAlerta("Exageración", "No puedes usar más de 10,000 " + uni + " en una sola porción.");
            return false;
        }
        if ((uni.equals("und") || uni.equals("paquete")) && cant > 50) {
            mostrarAlerta("Exageración", "No puedes usar más de 50 " + uni + " en una receta individual.");
            return false;
        }
        return true;
    }

    private String formatearInsumo(Insumo insumo) {
        if (insumo == null) return "";
        String uni = obtenerUnidadLimpia(insumo);
        return uni.isEmpty() ? insumo.getNombre() : insumo.getNombre() + " (" + uni + ")";
    }

    private String obtenerUnidadLimpia(Insumo insumo) {
        return (insumo != null && insumo.getUnidad() != null) ? insumo.getUnidad().trim() : "";
    }

    private static void mostrarAlerta(String titulo, String mensaje) {
        AlertaPersonalizada.mostrarAlerta(titulo, mensaje, Alert.AlertType.WARNING);
    }
}