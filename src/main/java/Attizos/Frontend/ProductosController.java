package Attizos.Frontend;

import Attizos.Backend.AI.AuditoriaLocal;
import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.*;
import Attizos.Backend.Database.*;
import Attizos.Frontend.Network.WebSocketManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;

import java.util.*;
import java.io.File;
import java.text.Normalizer;

public class ProductosController {

    @FXML private TableView<Producto> tablaMenu;
    @FXML private TableColumn<Producto, Integer> colId;
    @FXML private TableColumn<Producto, String> colNombre, colCategoria, colStock, colTipo;
    @FXML private TableColumn<Producto, Double> colPrecio;

    @FXML private Label lblTituloFormulario, lblSubtituloTamano, lblTamanoBloqueado, lblAvisoImagenDefecto, lblUnidadInsumo;
    @FXML private Button btnAgregarIngrediente, btnGuardarProducto;
    @FXML private Button btnFiltroTodos, btnFiltroCocina, btnFiltroDirectos, btnFiltroSinStock, btnFiltroExtras;
    @FXML private TextField txtBuscador, txtNombre, txtPrecio, txtStock, txtCantidadReceta, txtBuscarInsumo;
    @FXML private ComboBox<String> cmbCategoria;
    @FXML private ComboBox<Insumo> cmbInsumos;

    @FXML private HBox hboxChecksTamano, hboxBotonesEdicion;
    @FXML private VBox vboxCategoria,vboxTamano, vboxImagenUnica, vboxPrecioUnico, vboxStock, vboxReceta, vboxVariantesTamano;

    @FXML private ImageView imgPreview;
    @FXML private TableView<DetalleRecetaUI> tablaRecetaFila;
    @FXML private TableColumn<DetalleRecetaUI, String> colRecetaInsumo;
    @FXML private TableColumn<DetalleRecetaUI, Double> colRecetaCant, colRecetaPequeno, colRecetaMediano, colRecetaGrande;
    @FXML private TableColumn<DetalleRecetaUI, Void> colRecetaAccion;
    

    @FXML private CheckBox chkTieneReceta, chkEsExtra, chkExtraCocina;
    @FXML private CheckBox chkTamanoPequeno, chkTamanoMediano, chkTamanoGrande;
    @FXML private TableColumn<Producto, String> colTamano;

    private ObservableList<Producto> masterData = FXCollections.observableArrayList();
    private FilteredList<Producto> filteredData;
    private File archivoImagenSeleccionada;
    private ObservableList<DetalleRecetaUI> recetaTemporal = FXCollections.observableArrayList();

    private ObservableList<Insumo> masterInsumos = FXCollections.observableArrayList();
    private FilteredList<Insumo> filteredInsumos;

    private Producto productoEnEdicion = null;
    private final List<VarianteTamanoUI> variantesUI = new ArrayList<>();
    private String filtroActivoTabla = "TODOS";
    
    @FXML
    public void initialize() {
        configurarTabla();
        inicializarVariantesTamanoUI();

        if (chkTieneReceta != null) {
            chkTieneReceta.setStyle("-fx-text-fill: #111111; -fx-font-weight: bold;");
            chkTieneReceta.selectedProperty().addListener((obs, oldVal, isChecked) -> {
                mostrarOcultarCamposRecetaStock(isChecked);
            });
        }

        if (chkTamanoPequeno != null) chkTamanoPequeno.selectedProperty().addListener((o, a, b) -> actualizarModoTamanos());
        if (chkTamanoMediano != null) chkTamanoMediano.selectedProperty().addListener((o, a, b) -> actualizarModoTamanos());
        if (chkTamanoGrande != null) chkTamanoGrande.selectedProperty().addListener((o, a, b) -> actualizarModoTamanos());

        if (vboxCategoria != null) { vboxCategoria.setVisible(true); vboxCategoria.setManaged(true); }
        mostrarOcultarCamposRecetaStock(false);
        actualizarModoTamanos();

        colRecetaInsumo.setCellValueFactory(new PropertyValueFactory<>("nombreInsumo"));
        configurarColumnasRecetaEditables();
        configurarColumnaAccionesReceta();

        colTamano.setCellValueFactory(cellData -> {
            String t = cellData.getValue().getTamano();
            return new SimpleStringProperty(t.isEmpty() ? "-" : t);
        });
        tablaRecetaFila.setItems(recetaTemporal);
        tablaRecetaFila.setPrefHeight(155);

        configurarMenuContextualReceta();
        configurarMenuContextualTablaMenu();
        filteredInsumos = new FilteredList<>(masterInsumos, p -> true);
        cmbInsumos.setItems(filteredInsumos);
        cargarMenu();
        cargarCategoriasUnicas();
        cargarInsumos();

        cmbInsumos.setStyle("-fx-base: #FFFFFF; -fx-background-color: #F5F5F5; -fx-border-color: #DDDDDD; -fx-border-radius: 5;");
        cmbInsumos.setCellFactory(lv -> new ListCell<Insumo>() {
            @Override
            protected void updateItem(Insumo item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("-fx-background-color: transparent;");
                } else {
                    String uni = (item.getUnidad() != null && !item.getUnidad().trim().isEmpty())
                            ? " (" + item.getUnidad().trim() + ")"
                            : "";
                    setText(item.getNombre() + uni);
                    setStyle("-fx-text-fill: #111111; -fx-font-weight: bold;");
                }
            }
        });

        cmbInsumos.setButtonCell(new ListCell<Insumo>() {
            @Override
            protected void updateItem(Insumo item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("Insumo...");
                    setStyle("-fx-text-fill: #555555; -fx-background-color: transparent;");
                } else {
                    String uni = (item.getUnidad() != null && !item.getUnidad().trim().isEmpty())
                            ? " (" + item.getUnidad().trim() + ")"
                            : "";
                    setText(item.getNombre() + uni);
                    setStyle("-fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-color: transparent;");
                }
            }
        });

        if (txtBuscarInsumo != null) {
            txtBuscarInsumo.textProperty().addListener((observable, oldValue, newValue) -> {
                filteredInsumos.setPredicate(insumo -> {
                    if (newValue == null || newValue.isEmpty()) return true;
                    String filtro = newValue.toLowerCase();
                    return insumo.getNombre().toLowerCase().contains(filtro);
                });
                if (newValue != null && !newValue.isEmpty()) {
                    cmbInsumos.show();
                }
            });
            txtBuscarInsumo.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.DOWN || event.getCode() == KeyCode.ENTER) {
                    cmbInsumos.requestFocus();
                    cmbInsumos.show();
                    event.consume();
                }
            });
        }

        cmbInsumos.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                String uni = (newVal.getUnidad() != null) ? newVal.getUnidad().trim() : "";
                txtCantidadReceta.setPromptText(uni.isEmpty() ? "Cant." : "Cant. (" + uni + ")");
                if (lblUnidadInsumo != null) {
                    String stockFmt = String.format("%.2f", newVal.getStockActual());
                    String textoUnidad = uni.isEmpty()
                            ? "📏 Insumo seleccionado: " + newVal.getNombre() + " (Stock: " + stockFmt + ")"
                            : "📏 Ingrese la cantidad en: " + uni.toUpperCase() + "   (Disponible: " + stockFmt + " " + uni + ")";
                    lblUnidadInsumo.setText(textoUnidad);
                    lblUnidadInsumo.setVisible(true);
                    lblUnidadInsumo.setManaged(true);
                }

                // Si ya está en la receta, cambiamos ➕ a 🔄 para actualizar directo sin alerta de duplicado
                DetalleRecetaUI existente = buscarDetalleEnReceta(newVal.getCodigo());
                if (existente != null) {
                    btnAgregarIngrediente.setText("🔄");
                    txtCantidadReceta.setText(String.valueOf(existente.getCantidad()));
                    txtCantidadReceta.selectAll();
                } else {
                    btnAgregarIngrediente.setText("➕");
                }
                txtCantidadReceta.requestFocus();
            } else {
                btnAgregarIngrediente.setText("➕");
                txtCantidadReceta.setPromptText("Cant.");
                if (lblUnidadInsumo != null) {
                    lblUnidadInsumo.setVisible(false);
                    lblUnidadInsumo.setManaged(false);
                }
            }
        });

        cmbInsumos.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                if (cmbInsumos.getSelectionModel().getSelectedItem() != null) {
                    agregarIngredienteVisual(new ActionEvent());
                }
                event.consume();
            }
        });
        UtilidadesUI.saltarConEnter(txtNombre, txtPrecio);
        UtilidadesUI.saltarConEnter(txtPrecio, txtStock);
        txtCantidadReceta.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                agregarIngredienteVisual(new ActionEvent());
                event.consume();
            }
        });

        if (txtBuscador != null) {
            txtBuscador.textProperty().addListener((observable, oldValue, newValue) -> aplicarFiltrosTabla());
        }

        WebSocketManager.setAccionMenu(() -> {
            new Thread(() -> {
                ConexionSQLite.sincronizarProductos();
                ArrayList<Producto> menuFresco = ConexionSQLite.obtenerMenuLocal();

                Platform.runLater(() -> {
                    if (menuFresco != null && !menuFresco.isEmpty()) {
                        App.attizos.getMenu().clear();
                        App.attizos.getMenu().addAll(menuFresco);
                    }
                    cargarMenu();
                    cargarCategoriasUnicas();
                    tablaMenu.refresh();
                });
            }).start();
        });
    }

    @FXML void filtrarTodos(ActionEvent e) { cambiarFiltroTabla("TODOS"); }
    @FXML void filtrarCocina(ActionEvent e) { cambiarFiltroTabla("COCINA"); }
    @FXML void filtrarDirectos(ActionEvent e) { cambiarFiltroTabla("DIRECTOS"); }
    @FXML void filtrarSinStock(ActionEvent e) { cambiarFiltroTabla("SIN_STOCK"); }

    private void cambiarFiltroTabla(String modo) {
        this.filtroActivoTabla = modo;
        actualizarEstiloBotonFiltro(btnFiltroTodos, "TODOS".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroCocina, "COCINA".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroDirectos, "DIRECTOS".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroSinStock, "SIN_STOCK".equals(modo));
        aplicarFiltrosTabla();
    }

    private void actualizarEstiloBotonFiltro(Button btn, boolean activo) {
        if (btn == null) return;
        btn.setStyle(activo
                ? "-fx-background-color: #111111; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 15; -fx-padding: 4 12; -fx-cursor: hand;"
                : "-fx-background-color: #EFEFEF; -fx-text-fill: #333333; -fx-font-weight: bold; -fx-background-radius: 15; -fx-padding: 4 12; -fx-cursor: hand;");
    }

    private void aplicarFiltrosTabla() {
        if (filteredData == null) return;
        String texto = (txtBuscador != null && txtBuscador.getText() != null)
                ? txtBuscador.getText().trim().toLowerCase()
                : "";

        filteredData.setPredicate(p -> {
            if ("COCINA".equals(filtroActivoTabla) && !p.tieneReceta()) return false;
            if ("DIRECTOS".equals(filtroActivoTabla) && p.tieneReceta()) return false;
            if ("SIN_STOCK".equals(filtroActivoTabla) && (p.tieneReceta() || p.getStock() > 0)) return false;

            if (texto.isEmpty()) return true;
            return p.getNombre().toLowerCase().contains(texto)
                    || p.getCategoria().toLowerCase().contains(texto)
                    || String.valueOf(p.getId()).contains(texto)
                    || p.getTamano().toLowerCase().contains(texto);
        });
    }

    private void inicializarVariantesTamanoUI() {
        variantesUI.clear();
        if (vboxVariantesTamano == null) return;
        vboxVariantesTamano.getChildren().clear();

        variantesUI.add(new VarianteTamanoUI("Pequeño", chkTamanoPequeno, this::copiarImagenAVariantes));
        variantesUI.add(new VarianteTamanoUI("Mediano", chkTamanoMediano, this::copiarImagenAVariantes));
        variantesUI.add(new VarianteTamanoUI("Grande", chkTamanoGrande, this::copiarImagenAVariantes));

        for (VarianteTamanoUI v : variantesUI) {
            vboxVariantesTamano.getChildren().add(v.contenedor);
        }
    }

    private void copiarImagenAVariantes(VarianteTamanoUI origen) {
        if (origen.archivoImagen == null && (origen.urlImagenExistente == null || origen.urlImagenExistente.isEmpty())) {
            mostrarAlerta("Sin imagen", "Primero sube una imagen en " + origen.tamano + " para copiarla a los demás.");
            return;
        }
        Image imgActual = origen.imgPreview.getImage();
        for (VarianteTamanoUI destino : variantesUI) {
            if (destino != origen && destino.checkBox != null && destino.checkBox.isSelected()) {
                destino.archivoImagen = origen.archivoImagen;
                destino.urlImagenExistente = origen.urlImagenExistente;
                destino.imgPreview.setImage(imgActual);
            }
        }
        mostrarExito("Imagen Copiada", "Se aplicó la imagen de " + origen.tamano + " a los demás tamaños seleccionados.");
    }

    private boolean productoTieneTamanoFijo(Producto p) {
        if (p == null) return false;
        String t = p.getTamano();
        return t != null && !t.trim().isEmpty() && !t.equalsIgnoreCase("Sin tamaño");
    }

    private boolean hayTamanosMultiplesActivos() {
        if (productoEnEdicion != null && productoTieneTamanoFijo(productoEnEdicion)) {
            return false;
        }
        return (chkTamanoPequeno != null && chkTamanoPequeno.isSelected())
                || (chkTamanoMediano != null && chkTamanoMediano.isSelected())
                || (chkTamanoGrande != null && chkTamanoGrande.isSelected());
    }

    private void actualizarModoTamanos() {
        boolean multi = hayTamanosMultiplesActivos();
        boolean esCocina = (chkTieneReceta != null && chkTieneReceta.isSelected());

        // Si estamos editando un producto sin tamaño y el usuario marca por primera vez un tamaño,
        // precargamos sus datos actuales en esa primera variante para ahorrarle trabajo.
        if (multi && productoEnEdicion != null && !productoTieneTamanoFijo(productoEnEdicion)) {
            VarianteTamanoUI primeraMarcada = variantesUI.stream()
                    .filter(v -> v.checkBox != null && v.checkBox.isSelected())
                    .findFirst()
                    .orElse(null);
            if (primeraMarcada != null && primeraMarcada.txtPrecio.getText().trim().isEmpty()) {
                primeraMarcada.txtPrecio.setText(String.valueOf(productoEnEdicion.getPrecio()));
                primeraMarcada.txtStock.setText(String.valueOf((int) productoEnEdicion.getStock()));
                primeraMarcada.urlImagenExistente = productoEnEdicion.getImagenURL();
                primeraMarcada.imgPreview.setImage(UtilidadesImagen.obtenerImagenOptimizada(productoEnEdicion.getImagenURL()));
            }
        }

        if (vboxImagenUnica != null) { vboxImagenUnica.setVisible(!multi); vboxImagenUnica.setManaged(!multi); }
        if (vboxPrecioUnico != null) { vboxPrecioUnico.setVisible(!multi); vboxPrecioUnico.setManaged(!multi); }
        if (vboxStock != null) {
            boolean mostrarStockUnico = !multi && !esCocina;
            vboxStock.setVisible(mostrarStockUnico);
            vboxStock.setManaged(mostrarStockUnico);
        }

        if (vboxVariantesTamano != null) {
            vboxVariantesTamano.setVisible(multi);
            vboxVariantesTamano.setManaged(multi);
            for (VarianteTamanoUI v : variantesUI) {
                boolean activo = v.checkBox != null && v.checkBox.isSelected();
                v.contenedor.setVisible(activo);
                v.contenedor.setManaged(activo);
                v.boxStock.setVisible(!esCocina);
                v.boxStock.setManaged(!esCocina);
            }
        }

        if (colRecetaCant != null) colRecetaCant.setVisible(!multi);
        if (colRecetaPequeno != null) colRecetaPequeno.setVisible(multi && chkTamanoPequeno.isSelected());
        if (colRecetaMediano != null) colRecetaMediano.setVisible(multi && chkTamanoMediano.isSelected());
        if (colRecetaGrande != null) colRecetaGrande.setVisible(multi && chkTamanoGrande.isSelected());
        if (tablaRecetaFila != null) tablaRecetaFila.refresh();
    }

    private void mostrarOcultarCamposRecetaStock(boolean esCocina) {
        if (esCocina && txtStock != null) txtStock.clear();
        if (vboxReceta != null) {
            vboxReceta.setVisible(esCocina);
            vboxReceta.setManaged(esCocina);
            tablaRecetaFila.setPrefHeight(esCocina ? 250 : 155);
        }
        actualizarModoTamanos();
    }
    
    private void configurarMenuContextualReceta() {
        ContextMenu contextMenu = new ContextMenu();
        MenuItem itemModificar = new MenuItem("✏ Modificar cantidad");
        MenuItem itemEliminar = new MenuItem("🗑 Eliminar");

        itemModificar.setOnAction(e -> {
            DetalleRecetaUI seleccionado = tablaRecetaFila.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                String uniTexto = seleccionado.getUnidad();
                String sufijo = uniTexto.isEmpty() ? "" : " (" + uniTexto + ")";
                String pregunta = uniTexto.isEmpty()
                        ? "Ingrese la nueva cantidad:"
                        : "Ingrese la nueva cantidad en " + uniTexto + ":";

                DialogoPersonalizado.mostrarDialogo(
                        "Modificar Cantidad",
                        "Modificando: " + seleccionado.getNombreInsumo() + sufijo,
                        pregunta,
                        String.valueOf(seleccionado.getCantidad())
                ).ifPresent(nuevaCant -> {
                    try {
                        double cant = Double.parseDouble(nuevaCant.trim().replace(",", "."));

                        if (cant < 0.001) { mostrarAlerta("Error", "La cantidad debe ser mayor a 0.001"); return; }
                        String uni = uniTexto.toLowerCase();
                        if ((uni.equals("kg") || uni.equals("lt")) && cant > 10) { mostrarAlerta("Exageración", "No puedes usar más de 10 " + uni + " en un plato."); return; }
                        if ((uni.equals("g") || uni.equals("ml")) && cant > 10000) { mostrarAlerta("Exageración", "No puedes usar más de 10,000 " + uni + " en un plato."); return; }
                        if ((uni.equals("und") || uni.equals("paquete")) && cant > 50) { mostrarAlerta("Exageración", "No puedes usar más de 50 " + uni + " en un plato."); return; }

                        seleccionado.setCantidad(cant);
                        tablaRecetaFila.refresh();
                    } catch (NumberFormatException ex) {
                        mostrarAlerta("Error", "Ingrese un número válido");
                    }
                });
            }
        });

        itemEliminar.setOnAction(e -> {
            DetalleRecetaUI seleccionado = tablaRecetaFila.getSelectionModel().getSelectedItem();
            if (seleccionado != null) recetaTemporal.remove(seleccionado);
        });

        contextMenu.getItems().addAll(itemModificar, itemEliminar);

        tablaRecetaFila.setRowFactory(tv -> {
            TableRow<DetalleRecetaUI> row = new TableRow<>();
            row.setOnContextMenuRequested(event -> {
                if (!row.isEmpty()) {
                    tablaRecetaFila.getSelectionModel().select(row.getItem());
                    contextMenu.show(row, event.getScreenX(), event.getScreenY());
                } else {
                    contextMenu.hide();
                }
            });
            return row;
        });
    }
    private void configurarTabla() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colCategoria.setCellValueFactory(new PropertyValueFactory<>("categoria"));
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precio"));
        colStock.setCellValueFactory(cellData -> {
            Producto p = cellData.getValue();
            return new SimpleStringProperty(p.tieneReceta() ? "Cocina" : String.valueOf((int) p.getStock()));
        });
        colTipo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().tieneReceta() ? "Preparación" : "Directo"));

        filteredData = new FilteredList<>(masterData, p -> true);
        tablaMenu.setItems(filteredData);
    }
    @FXML
    void seleccionarImagen(ActionEvent event) {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg"));
        archivoImagenSeleccionada = fc.showOpenDialog(null);
        if (archivoImagenSeleccionada != null) {
            imgPreview.setImage(new Image(archivoImagenSeleccionada.toURI().toString()));
            if (lblAvisoImagenDefecto != null) {
                lblAvisoImagenDefecto.setText("✅ Imagen lista: " + archivoImagenSeleccionada.getName());
            }
        }
    }

    private DetalleRecetaUI buscarDetalleEnReceta(String codigoInsumo) {
        for (DetalleRecetaUI det : recetaTemporal) {
            if (det.getInsumo().getCodigo().equals(codigoInsumo)) {
                return det;
            }
        }
        return null;
    }
    @FXML
    void agregarIngredienteVisual(ActionEvent event) {
        Insumo insumoSeleccionado = cmbInsumos.getSelectionModel().getSelectedItem();
        String cantTexto = txtCantidadReceta.getText().trim();

        if (insumoSeleccionado == null || cantTexto.isEmpty()) {
            mostrarAlerta("Datos incompletos", "Seleccione un insumo y digite la cantidad.");
            return;
        }

        try {
            double cantidad = Double.parseDouble(cantTexto.replace(",", "."));
            String uni = (insumoSeleccionado.getUnidad() != null) ? insumoSeleccionado.getUnidad().trim() : "";
            if (!validarCantidadInsumo(uni, cantidad)) return;

            DetalleRecetaUI existente = buscarDetalleEnReceta(insumoSeleccionado.getCodigo());
            if (existente != null) {
                existente.setCantidad(cantidad);
                tablaRecetaFila.refresh();
            } else {
                recetaTemporal.add(new DetalleRecetaUI(insumoSeleccionado, cantidad));
            }

            cmbInsumos.getSelectionModel().clearSelection();
            txtCantidadReceta.clear();
            if (txtBuscarInsumo != null) {
                txtBuscarInsumo.clear();
                Platform.runLater(() -> txtBuscarInsumo.requestFocus());
            }
        } catch (NumberFormatException e) {
            mostrarAlerta("Error", "Cantidad inválida. Ingrese un número válido (Ej: 1.5).");
        }
    }
    private Producto buscarDuplicadoActivo(String nombre, String tamano, int idIgnorar) {
        String normNombre = normalizarTexto(nombre);
        String normTam = (tamano == null || tamano.equalsIgnoreCase("Sin tamaño")) ? "" : normalizarTexto(tamano);

        for (Producto p : masterData) {
            if (p.getId() == idIgnorar) continue;
            String pTam = normalizarTexto(p.getTamano());
            if (normalizarTexto(p.getNombre()).equals(normNombre) && pTam.equals(normTam)) {
                return p;
            }
        }
        return null;
    }

    private void bloquearBotonGuardar(boolean bloquear, String texto) {
        if (btnGuardarProducto != null) {
            btnGuardarProducto.setDisable(bloquear);
            btnGuardarProducto.setText(texto);
        }
    }
    @FXML
    void guardarNuevoProducto(ActionEvent event) {
        if (productoEnEdicion != null) {
            guardarEdicionProducto();
            return;
        }

        try {
            String nombre = txtNombre.getText().trim();
            if (nombre.isEmpty()) { mostrarAlerta("Error", "Debe escribir el nombre del producto."); return; }

            String cat = cmbCategoria.getEditor().getText().trim();
            if (cat.isEmpty()) { mostrarAlerta("Error", "Debe escribir o seleccionar una categoría."); return; }
            if (normalizarTexto(cat).equals("promocion") || normalizarTexto(cat).equals("promociones")) {
                mostrarAlerta("Categoría Reservada", "Las promociones deben crearse desde el botón 'Promociones'.");
                return;
            }
            cat = resolverCategoriaInteligente(cat);
            cmbCategoria.getEditor().setText(cat);

            boolean usaReceta = (chkTieneReceta != null && chkTieneReceta.isSelected());
            if (usaReceta && recetaTemporal.isEmpty()) {
                mostrarAlerta("Error", "La receta no puede estar vacía.");
                return;
            }

            // ==================== FLUJO 1: CREACIÓN MÚLTIPLE POR TAMAÑOS ====================
            if (hayTamanosMultiplesActivos()) {
                List<VarianteTamanoUI> seleccionadas = variantesUI.stream()
                        .filter(v -> v.checkBox != null && v.checkBox.isSelected())
                        .toList();

                for (VarianteTamanoUI v : seleccionadas) {
                    Producto duplicado = buscarDuplicadoActivo(nombre, v.tamano, -1);
                    if (duplicado != null) {
                        boolean abrir = AlertaPersonalizada.mostrarConfirmacion(
                                "Producto Duplicado",
                                "Ya existe \"" + duplicado.getNombreConTamano() + "\" en el menú.\n\n¿Desea abrirlo para editar en lugar de duplicarlo?"
                        );
                        if (abrir) cargarProductoParaEdicion(duplicado);
                        return;
                    }

                    String pTxt = v.txtPrecio.getText().trim().replace(",", ".");
                    if (pTxt.isEmpty()) { mostrarAlerta("Error", "Ingrese el precio para el tamaño " + v.tamano + "."); return; }
                    double precioV = Double.parseDouble(pTxt);
                    if (precioV < 0) { mostrarAlerta("Error", "El precio de " + v.tamano + " no puede ser negativo."); return; }

                    if (!usaReceta && !v.txtStock.getText().trim().isEmpty()) {
                        int st = Integer.parseInt(v.txtStock.getText().trim());
                        if (st < 0) { mostrarAlerta("Error", "El stock de " + v.tamano + " no puede ser negativo."); return; }
                    }
                }

                // Capturar costos iniciales en hilo FX antes de lanzar hilo de red
                Map<String, Double> costosIniciales = new HashMap<>();
                for (VarianteTamanoUI v : seleccionadas) {
                    int stockV = (!usaReceta && !v.txtStock.getText().trim().isEmpty())
                            ? Integer.parseInt(v.txtStock.getText().trim())
                            : 0;
                    if (!usaReceta && stockV > 0) {
                        Optional<String> costoOpt = DialogoPersonalizado.mostrarDialogo(
                                "Registrar Compra (" + v.tamano + ")",
                                "Compra inicial de " + nombre + " (" + v.tamano + ") - " + stockV + " und.",
                                "¿Cuánto costó esta compra? (Bs):",
                                "0"
                        );
                        if (costoOpt.isPresent()) {
                            double c = Double.parseDouble(costoOpt.get().replace(",", "."));
                            if (c < 0) { mostrarAlerta("Error", "El costo no puede ser negativo."); return; }
                            costosIniciales.put(v.tamano, c);
                        }
                    }
                }

                final String catFinal = cat;
                final List<DetalleRecetaUI> copiaReceta = new ArrayList<>(recetaTemporal);
                bloquearBotonGuardar(true, "⏳ Guardando tamaños...");

                new Thread(() -> {
                    int creados = 0;
                    List<Producto> nuevosCreados = new ArrayList<>();
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";

                    for (VarianteTamanoUI v : seleccionadas) {
                        double precioV = Double.parseDouble(v.txtPrecio.getText().trim().replace(",", "."));
                        int stockV = (!usaReceta && !v.txtStock.getText().trim().isEmpty())
                                ? Integer.parseInt(v.txtStock.getText().trim())
                                : 0;

                        String nombreImg = "default.png";
                        if (v.archivoImagen != null) {
                            nombreImg = UtilidadesImagen.guardarImagenLocal(v.archivoImagen, nombre + "_" + v.tamano);
                        } else if (v.urlImagenExistente != null && !v.urlImagenExistente.isEmpty()) {
                            nombreImg = v.urlImagenExistente;
                        }

                        Producto nuevo = new Producto(0, nombre, precioV, catFinal, stockV, nombreImg, "Activo");
                        nuevo.setTamano(v.tamano);

                        if (usaReceta) {
                            Receta r = new Receta();
                            for (DetalleRecetaUI det : copiaReceta) {
                                r.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidadPorTamano(v.tamano));
                            }
                            nuevo.setReceta(r);
                        }

                        if (ApiClient.guardarProductoEnServidor(nuevo)) {
                            if (usaReceta && nuevo.getReceta() != null) {
                                ApiClient.guardarRecetaEnServidor(nuevo.getId(), nuevo.getReceta());
                            } else if (costosIniciales.getOrDefault(v.tamano, 0.0) > 0) {
                                ApiClient.registrarEgresoEnServidor("Compra Inicial: " + nuevo.getNombreConTamano(), costosIniciales.get(v.tamano));
                            }
                            App.registrarAuditoria(operador, "Producto", nuevo.getNombreConTamano(), "Creación", stockV, "Creación por tamaño (" + v.tamano + ")");
                            nuevosCreados.add(nuevo);
                            creados++;
                        }
                    }

                    final int totalCreados = creados;
                    Platform.runLater(() -> {
                        bloquearBotonGuardar(false, "💾 GUARDAR PRODUCTO FINAL");
                        if (totalCreados > 0) {
                            App.attizos.getMenu().addAll(nuevosCreados);
                            sincronizarDespuesDeGuardar();
                            cargarMenu();
                            cargarCategoriasUnicas();
                            mostrarExito("Éxito", "Se crearon " + totalCreados + " productos con sus respectivos tamaños.");
                            limpiarFormulario();
                        } else {
                            mostrarAlerta("Error", "No se pudieron guardar los productos en el servidor.");
                        }
                    });
                }).start();
                return;
            }

            // ==================== FLUJO 2: CREACIÓN ÚNICA (SIN TAMAÑO) ====================
            Producto duplicado = buscarDuplicadoActivo(nombre, "Sin tamaño", -1);
            if (duplicado != null) {
                boolean abrir = AlertaPersonalizada.mostrarConfirmacion(
                        "Producto Duplicado",
                        "Ya existe \"" + duplicado.getNombre() + "\" en el menú.\n\n¿Desea abrirlo para editar?"
                );
                if (abrir) cargarProductoParaEdicion(duplicado);
                return;
            }

            double precio = Double.parseDouble(txtPrecio.getText().replace(",", "."));
            if (precio < 0) { mostrarAlerta("Error", "El precio no puede ser negativo."); return; }

            int stock = 0;
            if (!usaReceta && vboxStock != null && vboxStock.isVisible() && !txtStock.getText().isEmpty()) {
                stock = Integer.parseInt(txtStock.getText());
                if (stock < 0) { mostrarAlerta("Error", "El stock no puede ser negativo."); return; }
            }

            double costoCompraInicial = 0;
            if (stock > 0 && !usaReceta) {
                Optional<String> costoOpt = DialogoPersonalizado.mostrarDialogo(
                        "Registrar Compra",
                        "Registrando compra inicial para: " + nombre,
                        "¿Cuánto costó esta compra? (Bs):",
                        "0"
                );
                if (costoOpt.isEmpty()) return;
                costoCompraInicial = Double.parseDouble(costoOpt.get().replace(",", "."));
                if (costoCompraInicial < 0) { mostrarAlerta("Error", "El costo no puede ser negativo."); return; }
            }

            String nombreArchivoImagen = (archivoImagenSeleccionada != null)
                    ? UtilidadesImagen.guardarImagenLocal(archivoImagenSeleccionada, nombre)
                    : "default.png";

            Producto nuevo = new Producto(0, nombre, precio, cat, stock, nombreArchivoImagen, "Activo");
            nuevo.setTamano("Sin tamaño");

            if (usaReceta) {
                Receta r = new Receta();
                for (DetalleRecetaUI det : recetaTemporal) {
                    r.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidad());
                }
                nuevo.setReceta(r);
            }

            final int cantFinal = stock;
            final double costoFinal = costoCompraInicial;
            bloquearBotonGuardar(true, "⏳ Guardando...");

            new Thread(() -> {
                boolean guardadoDB = ApiClient.guardarProductoEnServidor(nuevo);
                if (guardadoDB) {
                    if (usaReceta && nuevo.getReceta() != null) {
                        ApiClient.guardarRecetaEnServidor(nuevo.getId(), nuevo.getReceta());
                    } else if (cantFinal > 0 && costoFinal > 0) {
                        ApiClient.registrarEgresoEnServidor("Compra Inicial: " + nuevo.getNombre(), costoFinal);
                    }
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                    App.registrarAuditoria(operador, "Producto", nuevo.getNombre(), "Creación", cantFinal,
                            usaReceta ? "Nuevo producto de preparación" : "Nuevo producto directo");
                }

                Platform.runLater(() -> {
                    bloquearBotonGuardar(false, "💾 GUARDAR PRODUCTO FINAL");
                    if (guardadoDB) {
                        App.attizos.getMenu().add(nuevo);
                        sincronizarDespuesDeGuardar();
                        cargarMenu();
                        cargarCategoriasUnicas();
                        mostrarExito("Éxito", "Producto guardado correctamente.");
                        limpiarFormulario();
                    } else {
                        mostrarAlerta("Error", "No se pudo guardar el producto en el servidor.");
                    }
                });
            }).start();

        } catch (NumberFormatException e) {
            mostrarAlerta("Error", "Verifique que el precio y el stock sean números válidos.");
        } catch (Exception e) {
            mostrarAlerta("Error", "Ocurrió un error al guardar: " + e.getMessage());
        }
    }
private void guardarEdicionProducto() {
        try {
            String nombre = txtNombre.getText().trim();
            if (nombre.isEmpty()) { mostrarAlerta("Error", "Debe escribir el nombre del producto."); return; }

            String cat = cmbCategoria.getEditor().getText().trim();
            if (cat.isEmpty()) { mostrarAlerta("Error", "Debe escribir o seleccionar una categoría."); return; }
            if (normalizarTexto(cat).equals("promocion") || normalizarTexto(cat).equals("promociones")) {
                mostrarAlerta("Categoría Reservada", "Las promociones deben crearse desde el botón 'Promociones'.");
                return;
            }
            if (!cat.equalsIgnoreCase(productoEnEdicion.getCategoria())) {
                cat = resolverCategoriaInteligente(cat);
                cmbCategoria.getEditor().setText(cat);
            }

            boolean usaReceta = (chkTieneReceta != null && chkTieneReceta.isSelected());
            if (usaReceta && recetaTemporal.isEmpty()) {
                mostrarAlerta("Error", "La receta no puede estar vacía.");
                return;
            }

            // CASO ESPECIAL: Producto originalmente SIN TAMAÑO al que ahora se le marcaron tamaños
            if (!productoTieneTamanoFijo(productoEnEdicion) && hayTamanosMultiplesActivos()) {
                List<VarianteTamanoUI> seleccionadas = variantesUI.stream()
                        .filter(v -> v.checkBox != null && v.checkBox.isSelected())
                        .toList();

                for (int i = 0; i < seleccionadas.size(); i++) {
                    VarianteTamanoUI v = seleccionadas.get(i);
                    int ignorarId = (i == 0) ? productoEnEdicion.getId() : -1;
                    Producto duplicado = buscarDuplicadoActivo(nombre, v.tamano, ignorarId);
                    if (duplicado != null) {
                        mostrarAlerta("Duplicado", "Ya existe \"" + duplicado.getNombreConTamano() + "\" en el menú.");
                        return;
                    }
                    double precioV = Double.parseDouble(v.txtPrecio.getText().trim().replace(",", "."));
                    if (precioV < 0) { mostrarAlerta("Error", "El precio de " + v.tamano + " no puede ser negativo."); return; }
                }

                final String catFinal = cat;
                final List<DetalleRecetaUI> copiaReceta = new ArrayList<>(recetaTemporal);
                bloquearBotonGuardar(true, "⏳ Actualizando y creando tamaños...");

                new Thread(() -> {
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                    List<Producto> nuevosExtra = new ArrayList<>();
                    boolean exitoPrincipal = false;

                    for (int i = 0; i < seleccionadas.size(); i++) {
                        VarianteTamanoUI v = seleccionadas.get(i);
                        double precioV = Double.parseDouble(v.txtPrecio.getText().trim().replace(",", "."));
                        int stockV = (!usaReceta && !v.txtStock.getText().trim().isEmpty())
                                ? Integer.parseInt(v.txtStock.getText().trim())
                                : 0;

                        String imgFinal = productoEnEdicion.getImagenURL();
                        if (v.archivoImagen != null) {
                            imgFinal = UtilidadesImagen.guardarImagenLocal(v.archivoImagen, nombre + "_" + v.tamano);
                        } else if (v.urlImagenExistente != null && !v.urlImagenExistente.isEmpty()) {
                            imgFinal = v.urlImagenExistente;
                        }

                        if (i == 0) {
                            // El primer tamaño convierte al producto actual conservando su ID
                            productoEnEdicion.setNombre(nombre);
                            productoEnEdicion.setPrecio(precioV);
                            productoEnEdicion.setCategoria(catFinal);
                            productoEnEdicion.setTamano(v.tamano);
                            productoEnEdicion.setImagenURL(imgFinal);

                            if (usaReceta) {
                                Receta r = new Receta();
                                for (DetalleRecetaUI det : copiaReceta) {
                                    r.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidadPorTamano(v.tamano));
                                }
                                productoEnEdicion.setReceta(r);
                            } else {
                                productoEnEdicion.setStock(stockV);
                                productoEnEdicion.setReceta(null);
                                productoEnEdicion.setTieneReceta(false);
                            }

                            exitoPrincipal = ApiClient.actualizarProductoEnServidor(productoEnEdicion);
                            if (exitoPrincipal && usaReceta && productoEnEdicion.getReceta() != null) {
                                ApiClient.guardarRecetaEnServidor(productoEnEdicion.getId(), productoEnEdicion.getReceta());
                            }
                        } else {
                            // Los demás tamaños se crean como nuevos productos
                            Producto nuevo = new Producto(0, nombre, precioV, catFinal, stockV, imgFinal, "Activo");
                            nuevo.setTamano(v.tamano);
                            if (usaReceta) {
                                Receta r = new Receta();
                                for (DetalleRecetaUI det : copiaReceta) {
                                    r.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidadPorTamano(v.tamano));
                                }
                                nuevo.setReceta(r);
                            }
                            if (ApiClient.guardarProductoEnServidor(nuevo)) {
                                if (usaReceta && nuevo.getReceta() != null) {
                                    ApiClient.guardarRecetaEnServidor(nuevo.getId(), nuevo.getReceta());
                                }
                                nuevosExtra.add(nuevo);
                            }
                        }
                    }

                    final boolean ok = exitoPrincipal;
                    Platform.runLater(() -> {
                        bloquearBotonGuardar(false, "💾 GUARDAR PRODUCTO FINAL");
                        if (ok) {
                            App.attizos.getMenu().addAll(nuevosExtra);
                            App.registrarAuditoria(operador, "Producto", nombre, "Asignación Tamaños", 0, "Convertido a " + seleccionadas.size() + " tamaños");
                            sincronizarDespuesDeGuardar();
                            cargarMenu();
                            cargarCategoriasUnicas();
                            mostrarExito("Actualizado", "Tamaños asignados y guardados correctamente.");
                            limpiarFormulario();
                        } else {
                            mostrarAlerta("Error", "No se pudo actualizar el producto principal.");
                        }
                    });
                }).start();
                return;
            }

            // CASO NORMAL: Edición de producto único o con tamaño fijo bloqueado
            double precio = Double.parseDouble(txtPrecio.getText().trim().replace(",", "."));
            if (precio < 0) { mostrarAlerta("Error", "El precio no puede ser negativo."); return; }

            int stock = (int) productoEnEdicion.getStock();
            if (!usaReceta && txtStock != null && !txtStock.getText().trim().isEmpty()) {
                stock = Integer.parseInt(txtStock.getText().trim());
                if (stock < 0) { mostrarAlerta("Error", "El stock no puede ser negativo."); return; }
            }

            productoEnEdicion.setNombre(nombre);
            productoEnEdicion.setPrecio(precio);
            productoEnEdicion.setCategoria(cat);
            // Nota: si tenía tamaño fijo, NO se toca productoEnEdicion.setTamano(...)

            if (archivoImagenSeleccionada != null) {
                String nuevaImg = UtilidadesImagen.guardarImagenLocal(archivoImagenSeleccionada, nombre);
                productoEnEdicion.setImagenURL(nuevaImg);
            }

            if (usaReceta) {
                Receta r = new Receta();
                for (DetalleRecetaUI det : recetaTemporal) {
                    r.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidad());
                }
                productoEnEdicion.setReceta(r);
            } else {
                productoEnEdicion.setStock(stock);
                productoEnEdicion.setReceta(null);
                productoEnEdicion.setTieneReceta(false);
            }

            bloquearBotonGuardar(true, "⏳ Actualizando...");
            new Thread(() -> {
                boolean actualizado = ApiClient.actualizarProductoEnServidor(productoEnEdicion);
                if (actualizado && usaReceta && productoEnEdicion.getReceta() != null) {
                    ApiClient.guardarRecetaEnServidor(productoEnEdicion.getId(), productoEnEdicion.getReceta());
                }

                Platform.runLater(() -> {
                    bloquearBotonGuardar(false, "💾 GUARDAR PRODUCTO FINAL");
                    if (actualizado) {
                        String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                        App.registrarAuditoria(operador, "Producto", productoEnEdicion.getNombreConTamano(), "Edición", productoEnEdicion.getStock(), "Actualización general del producto");
                        sincronizarDespuesDeGuardar();
                        tablaMenu.refresh();
                        cargarCategoriasUnicas();
                        mostrarExito("Producto Actualizado", "Los cambios de \"" + productoEnEdicion.getNombreConTamano() + "\" se guardaron correctamente.");
                        limpiarFormulario();
                    } else {
                        mostrarAlerta("Error", "No se pudo actualizar el producto en el servidor.");
                    }
                });
            }).start();

        } catch (NumberFormatException e) {
            mostrarAlerta("Error", "Verifique que el precio y el stock sean números válidos.");
        } catch (Exception e) {
            mostrarAlerta("Error", "Ocurrió un error al actualizar: " + e.getMessage());
        }
    }

    @FXML
    void duplicarProductoEnEdicion(ActionEvent event) {
        Producto base = (productoEnEdicion != null)
                ? productoEnEdicion
                : tablaMenu.getSelectionModel().getSelectedItem();
        if (base == null) return;

        cargarProductoParaEdicion(base);
        // Pasamos de modo edición a modo creación con los datos precargados
        productoEnEdicion = null;
        if (lblTituloFormulario != null) lblTituloFormulario.setText("📋 Duplicando Producto");
        if (btnGuardarProducto != null) {
            btnGuardarProducto.setText("💾 GUARDAR COPIA");
            btnGuardarProducto.setStyle("-fx-background-color: linear-gradient(to right, #00ff88, #00cc6a); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;");
        }
        if (hboxBotonesEdicion != null) {
            hboxBotonesEdicion.setVisible(false);
            hboxBotonesEdicion.setManaged(false);
        }
        if (lblTamanoBloqueado != null) { lblTamanoBloqueado.setVisible(false); lblTamanoBloqueado.setManaged(false); }
        if (hboxChecksTamano != null) { hboxChecksTamano.setVisible(true); hboxChecksTamano.setManaged(true); }

        txtNombre.setText(base.getNombre() + " (Copia)");
        txtNombre.requestFocus();
        txtNombre.selectAll();
    }
    @FXML
    void cancelarEdicion(ActionEvent event) {
        limpiarFormulario();
    }
    private void sincronizarDespuesDeGuardar() {
        new Thread(() -> {
            ConexionSQLite.subirAuditoriaPendiente();
            if (!App.modoOffline) {
                ServicioNube.sincronizarImagenesPendientes();
            }
            ConexionSQLite.sincronizarProductos();
        }).start();
    }
    @FXML
    void sumarStockExistente(ActionEvent event) {
        Producto sel = tablaMenu.getSelectionModel().getSelectedItem();
        if (sel == null) { mostrarAlerta("Atención", "Seleccione un producto primero."); return; }
        if (sel.tieneReceta()) { mostrarAlerta("Inválido", "Stock controlado por cocina."); return; }

        DialogoPersonalizado.mostrarDialogo("Sumar Stock", "Añadiendo mercadería a: " + sel.getNombre(), "Ingrese la cantidad a sumar:", "")
                .ifPresent(cantStr -> {
                    try {
                        int cantidad = Integer.parseInt(cantStr);
                        if (cantidad <= 0) throw new NumberFormatException();

                        DialogoPersonalizado.mostrarDialogo("Costo de Compra", "Costo total por las " + cantidad + " unidades:", "¿Cuánto costó? (Bs):", "0")
                                .ifPresent(costoStr -> {
                                    try {
                                        double costoTotal = Double.parseDouble(costoStr.replace(",", "."));
                                        if(costoTotal < 0){ mostrarAlerta("Error", "El costo no puede ser negativo."); return; }
                                        new Thread(() ->{
                                            sel.aumentarStock(cantidad);
                                            boolean actualizado = ApiClient.actualizarProductoEnServidor(sel);
                                            Platform.runLater(() ->{
                                                if(actualizado){
                                                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                                                    App.registrarAuditoria(operador, "Producto", sel.getNombre(), "Ajuste Stock", cantidad, "Ingreso por compra");

                                                    new Thread(() -> {
                                                        ApiClient.registrarEgresoEnServidor("Compra mercadería: " + sel.getNombre(), costoTotal);
                                                        ConexionSQLite.subirAuditoriaPendiente();
                                                        ConexionSQLite.sincronizarProductos();
                                                    }).start();

                                                    tablaMenu.refresh();
                                                    mostrarExito("Stock Actualizado", "Stock sumado exitosamente.");
                                                }else{
                                                    sel.reducirStock(cantidad);
                                                    mostrarAlerta("Error", "No se pudo actualizar el stock.");
                                                }
                                            });
                                        }).start();
                                    } catch (NumberFormatException ex) {
                                        mostrarAlerta("Error", "El costo debe ser un número válido.");
                                    }
                                });
                    } catch (NumberFormatException e) {
                        mostrarAlerta("Error", "La cantidad debe ser un número entero mayor a 0.");
                    }
                });
    }

    @FXML
    void restarStock(ActionEvent event) {
        Producto sel = tablaMenu.getSelectionModel().getSelectedItem();
        if (sel == null) { mostrarAlerta("Atención", "Seleccione un producto primero."); return; }
        if (sel.tieneReceta()) { mostrarAlerta("Inválido", "No se puede restar de cocina."); return; }

        DialogoPersonalizado.mostrarDialogo("Restar Stock", "Dando de baja mercadería de: " + sel.getNombre(), "Ingrese la cantidad a restar:", "")
                .ifPresent(cantStr -> {
                    try {
                        int cantidad = Integer.parseInt(cantStr);
                        if (cantidad <= 0) { mostrarAlerta("Error","Ingrese cantidad válida. "); return; }

                        DialogoPersonalizado.mostrarDialogo("Justificación", "Motivo de la baja:", "Describa por qué (Ej: Caducado, Merma):", "")
                                .ifPresent(motivo -> {
                                    if (motivo.trim().isEmpty()) {
                                        mostrarAlerta("Obligatorio", "Debe justificar la baja.");
                                    } else if (sel.reducirStock(cantidad)) {
                                        boolean actualizado = ApiClient.actualizarProductoEnServidor(sel);
                                        if(actualizado) {
                                            String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                                            App.registrarAuditoria(operador, "Producto", sel.getNombre(), "Ajuste Stock", cantidad, "Baja de mercadería: " + motivo);

                                            new Thread(() -> {
                                                ConexionSQLite.subirAuditoriaPendiente();
                                                ConexionSQLite.sincronizarProductos();
                                            }).start();

                                            tablaMenu.refresh();
                                            mostrarExito("Baja Exitosa", "Se restaron " + cantidad + " unidades.\nMotivo: " + motivo);
                                        }else{
                                            sel.aumentarStock(cantidad);
                                            mostrarAlerta("Error", "No se puedo restar el stock. ");
                                        }
                                    } else {
                                        mostrarAlerta("Stock Insuficiente", "No hay suficiente stock para restar esa cantidad.");
                                    }
                                });
                    } catch (NumberFormatException e) {
                        mostrarAlerta("Error", "La cantidad debe ser un número entero mayor a 0.");
                    }
                });
    }

    @FXML
    void eliminarProducto(ActionEvent event) {
        Producto sel = tablaMenu.getSelectionModel().getSelectedItem();
        if (sel == null) { mostrarAlerta("Atención", "Seleccione un producto primero."); return; }

        DialogoPersonalizado.mostrarDialogo("Eliminar Producto","Eliminando permanentemente: "+sel.getNombre(),"Describa el motivo de la eliminación:","")
                .ifPresent(motivo ->{
                    if(motivo.trim().isEmpty()){
                        mostrarAlerta("Seguridad", "Es obligatorio escribir un motivo para eliminar el producto.");
                    }else {
                        Platform.runLater(() ->{
                            boolean eliminadoDB = ApiClient.inactivarProductoEnServidor(sel.getId());
                            if (eliminadoDB) {
                                App.attizos.getMenu().remove(sel);
                                cargarMenu();
                                String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";

                                new Thread( () -> {
                                    App.registrarAuditoria(operador, "Producto", sel.getNombre(), "Eliminación Lógica", sel.getStock(), motivo);
                                    ConexionSQLite.subirAuditoriaPendiente();
                                    ConexionSQLite.sincronizarProductos();
                                }).start();

                                mostrarExito("Eliminado", "Producto dado de baja. Ya no aparecerá en el menú.\nMotivo: " + motivo);
                            }
                        });

                    }
                });
    }

    private void cargarMenu() {
        masterData.clear();
        ArrayList<Producto> menuDB = App.attizos.getMenu();
        if(menuDB != null) {
            for(Producto p : menuDB) {
                if(p.getEstado() != null && p.getEstado().equals("Activo") && !p.isPromocion() && !p.getCategoria().equalsIgnoreCase("Promocion")) {
                    masterData.add(p);
                }
            }
        }
    }

    private void cargarInsumos() {
        masterInsumos.clear();
        HashMap<String, Insumo> inventarioDB = App.attizos.getInventario().getInventarioInsumos();
        if(inventarioDB != null){
            List<Insumo> insumos = inventarioDB.values().stream()
                    .sorted(Comparator.comparing(Insumo::getNombre, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            masterInsumos.addAll(insumos);
        }
    }

    private void cargarCategoriasUnicas() {
        Set<String> categorias = new HashSet<>();
        if (App.attizos.getMenu() != null) {
            for (Producto p : App.attizos.getMenu()) {
                if (p.getCategoria() != null && !p.getCategoria().equalsIgnoreCase("Promocion")) {
                    categorias.add(p.getCategoria());
                }
            }
        }
        cmbCategoria.setItems(FXCollections.observableArrayList(categorias));
    }

    private void limpiarFormulario() {
        productoEnEdicion = null;

        if (lblTituloFormulario != null) lblTituloFormulario.setText("Crear Nuevo Producto");
        if (btnGuardarProducto != null) {
            btnGuardarProducto.setDisable(false);
            btnGuardarProducto.setText("💾 GUARDAR PRODUCTO FINAL");
            btnGuardarProducto.setStyle("-fx-background-color: linear-gradient(to right, #00ff88, #00cc6a); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;");
        }
        if (hboxBotonesEdicion != null) {
            hboxBotonesEdicion.setVisible(false);
            hboxBotonesEdicion.setManaged(false);
        }

        if (lblSubtituloTamano != null) lblSubtituloTamano.setText("Tamaños (Marque uno o varios, o deje vacío si es único):");
        if (hboxChecksTamano != null) { hboxChecksTamano.setVisible(true); hboxChecksTamano.setManaged(true); }
        if (lblTamanoBloqueado != null) { lblTamanoBloqueado.setVisible(false); lblTamanoBloqueado.setManaged(false); }

        if (chkTamanoPequeno != null) chkTamanoPequeno.setSelected(false);
        if (chkTamanoMediano != null) chkTamanoMediano.setSelected(false);
        if (chkTamanoGrande != null) chkTamanoGrande.setSelected(false);
        for (VarianteTamanoUI v : variantesUI) {
            v.limpiar();
        }

        txtNombre.clear();
        txtPrecio.clear();
        if (txtStock != null) txtStock.clear();
        txtCantidadReceta.clear();
        txtCantidadReceta.setPromptText("Cant.");
        if (txtBuscarInsumo != null) txtBuscarInsumo.clear();

        imgPreview.setImage(null);
        archivoImagenSeleccionada = null;
        if (lblAvisoImagenDefecto != null) {
            lblAvisoImagenDefecto.setText("ℹ️ Si no subes foto, se usará la imagen por defecto.");
        }
        recetaTemporal.clear();

        if (chkTieneReceta != null) chkTieneReceta.setSelected(false);

        if (vboxCategoria != null) { vboxCategoria.setVisible(true); vboxCategoria.setManaged(true); }
        mostrarOcultarCamposRecetaStock(false);
        actualizarModoTamanos();

        cmbInsumos.getSelectionModel().clearSelection();
        if (cmbCategoria != null) { cmbCategoria.getEditor().clear(); }

        tablaRecetaFila.setPrefHeight(155);
    }
    private void mostrarAlerta(String t, String m) {
        AlertaPersonalizada.mostrarAlerta(t,m, Alert.AlertType.WARNING);
    }
    private void mostrarExito(String t, String m) {
        AlertaPersonalizada.mostrarAlerta(t,m, Alert.AlertType.INFORMATION);
    }

    private void configurarColumnasRecetaEditables() {
        configurarColumnaTamanoEditable(colRecetaCant, "Único");
        configurarColumnaTamanoEditable(colRecetaPequeno, "Pequeño");
        configurarColumnaTamanoEditable(colRecetaMediano, "Mediano");
        configurarColumnaTamanoEditable(colRecetaGrande, "Grande");
    }

    private void configurarColumnaAccionesReceta() {
        if (colRecetaAccion == null) return;
        colRecetaAccion.setCellFactory(col -> new TableCell<DetalleRecetaUI, Void>() {
            private final Button btnMenos = new Button("-");
            private final Button btnMas = new Button("+");
            private final Button btnQuitar = new Button("🗑");
            private final HBox box = new HBox(4, btnMenos, btnMas, btnQuitar);

            {
                box.setAlignment(Pos.CENTER);
                String estiloMini = "-fx-padding: 1 6; -fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 4; -fx-cursor: hand;";
                btnMenos.setStyle(estiloMini + "-fx-background-color: #F3F4F6; -fx-text-fill: #111111;");
                btnMas.setStyle(estiloMini + "-fx-background-color: #E8F5E9; -fx-text-fill: #218C4E;");
                btnQuitar.setStyle(estiloMini + "-fx-background-color: #FFEBEE; -fx-text-fill: #D32F2F;");

                btnMenos.setOnAction(e -> ajustarCantidadFila(getIndex(), -1));
                btnMas.setOnAction(e -> ajustarCantidadFila(getIndex(), 1));
                btnQuitar.setOnAction(e -> {
                    if (getIndex() >= 0 && getIndex() < recetaTemporal.size()) {
                        recetaTemporal.remove(getIndex());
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

    private void ajustarCantidadFila(int index, int direccion) {
        if (index < 0 || index >= recetaTemporal.size()) return;
        DetalleRecetaUI det = recetaTemporal.get(index);
        String uni = det.getUnidad().toLowerCase();
        double paso = (uni.equals("g") || uni.equals("ml")) ? 10.0
                : (uni.equals("kg") || uni.equals("lt")) ? 0.1
                : 1.0;

        double nueva = Math.round((det.getCantidad() + (paso * direccion)) * 1000.0) / 1000.0;
        if (nueva < 0.001) return;
        det.setCantidad(nueva);
        tablaRecetaFila.refresh();
    }

    private void configurarColumnaTamanoEditable(TableColumn<DetalleRecetaUI, Double> columna, String tamano) {
        if (columna == null) return;
        columna.setCellValueFactory(cellData -> new SimpleObjectProperty<>(cellData.getValue().getCantidadPorTamano(tamano)));
        columna.setCellFactory(col -> new TableCell<DetalleRecetaUI, Double>() {
            private TextField textField;

            @Override
            public void startEdit() {
                if (!isEmpty()) {
                    super.startEdit();
                    crearTextField();
                    setText(null);
                    setGraphic(textField);
                    textField.selectAll();
                    textField.requestFocus();
                }
            }

            @Override
            public void cancelEdit() {
                super.cancelEdit();
                setText(formatearValorConUnidad(getItem()));
                setGraphic(null);
            }

            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else if (isEditing()) {
                    if (textField != null) textField.setText(formatearNumeroLimpio(item));
                    setText(null);
                    setGraphic(textField);
                } else {
                    setText(formatearValorConUnidad(item));
                    setGraphic(null);
                    setStyle("-fx-alignment: CENTER; -fx-cursor: hand; -fx-font-weight: bold;");
                }
            }

            private void crearTextField() {
                textField = new TextField(formatearNumeroLimpio(getItem()));
                textField.setPrefWidth(55);
                textField.setOnKeyPressed(e -> {
                    if (e.getCode() == KeyCode.ENTER) {
                        confirmarCambio();
                        e.consume();
                    } else if (e.getCode() == KeyCode.ESCAPE) {
                        cancelEdit();
                        e.consume();
                    }
                });
                textField.focusedProperty().addListener((obs, oldV, newV) -> {
                    if (!newV && isEditing()) confirmarCambio();
                });
            }

            private void confirmarCambio() {
                DetalleRecetaUI det = getTableRow() != null ? getTableRow().getItem() : null;
                if (det == null) { cancelEdit(); return; }
                try {
                    double val = Double.parseDouble(textField.getText().trim().replace(",", "."));
                    if (!validarCantidadInsumo(det.getUnidad(), val)) {
                        cancelEdit();
                        return;
                    }
                    det.setCantidadPorTamano(tamano, val);
                    commitEdit(val);
                    tablaRecetaFila.refresh();
                } catch (NumberFormatException ex) {
                    mostrarAlerta("Error", "Ingrese un número válido.");
                    cancelEdit();
                }
            }

            private String formatearValorConUnidad(Double val) {
                if (val == null) return "";
                DetalleRecetaUI det = getTableRow() != null ? getTableRow().getItem() : null;
                String uni = (det != null) ? det.getUnidad() : "";
                String num = formatearNumeroLimpio(val);
                return uni.isEmpty() ? num : num + " " + uni;
            }

            private String formatearNumeroLimpio(Double val) {
                if (val == null) return "0";
                return (val == Math.floor(val)) ? String.valueOf(val.longValue()) : String.valueOf(val);
            }
        });
        tablaRecetaFila.setEditable(true);
    }

    private boolean validarCantidadInsumo(String uniTexto, double cant) {
        if (cant < 0.001) {
            mostrarAlerta("Error", "La cantidad debe ser mayor a 0.001.");
            return false;
        }
        String uni = uniTexto == null ? "" : uniTexto.trim().toLowerCase();
        if ((uni.equals("kg") || uni.equals("lt")) && cant > 10) {
            mostrarAlerta("Exageración", "No puedes usar más de 10 " + uni + " en un plato.");
            return false;
        }
        if ((uni.equals("g") || uni.equals("ml")) && cant > 10000) {
            mostrarAlerta("Exageración", "No puedes usar más de 10,000 " + uni + " en un plato.");
            return false;
        }
        if ((uni.equals("und") || uni.equals("paquete")) && cant > 50) {
            mostrarAlerta("Exageración", "No puedes usar más de 50 " + uni + " en un plato.");
            return false;
        }
        return true;
    }

    private static class VarianteTamanoUI {
        final String tamano;
        final CheckBox checkBox;
        final VBox contenedor;
        final ImageView imgPreview;
        final TextField txtPrecio;
        final VBox boxStock;
        final TextField txtStock;
        File archivoImagen;
        String urlImagenExistente;

        VarianteTamanoUI(String tamano, CheckBox checkBox, java.util.function.Consumer<VarianteTamanoUI> onCopiarATodos) {
            this.tamano = tamano;
            this.checkBox = checkBox;

            this.contenedor = new VBox(8);
            this.contenedor.setVisible(false);
            this.contenedor.setManaged(false);
            this.contenedor.setStyle("-fx-background-color: #FFFDF7; -fx-border-color: rgba(218, 165, 32, 0.55); -fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 10;");

            Label lblTitulo = new Label("📏 TAMAÑO: " + tamano.toUpperCase());
            lblTitulo.setStyle("-fx-font-weight: bold; -fx-text-fill: #8A6400; -fx-font-size: 12px;");

            this.imgPreview = new ImageView();
            this.imgPreview.setFitHeight(48);
            this.imgPreview.setFitWidth(48);
            this.imgPreview.setPreserveRatio(true);

            Button btnImg = new Button("🖼 Imagen");
            btnImg.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #CCCCCC; -fx-border-radius: 5; -fx-text-fill: #333333; -fx-font-size: 11px; -fx-cursor: hand;");
            btnImg.setOnAction(e -> {
                FileChooser fc = new FileChooser();
                fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg"));
                File f = fc.showOpenDialog(null);
                if (f != null) {
                    this.archivoImagen = f;
                    this.urlImagenExistente = null;
                    this.imgPreview.setImage(new Image(f.toURI().toString()));
                }
            });

            Button btnCopiar = new Button("📋 Copiar a todos");
            btnCopiar.setStyle("-fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-radius: 5; -fx-text-fill: #7A5C00; -fx-font-size: 10px; -fx-font-weight: bold; -fx-cursor: hand;");
            btnCopiar.setOnAction(e -> onCopiarATodos.accept(this));

            HBox filaImg = new HBox(8, this.imgPreview, btnImg, btnCopiar);
            filaImg.setAlignment(Pos.CENTER_LEFT);

            this.txtPrecio = new TextField();
            this.txtPrecio.setPromptText("Precio Bs");
            this.txtPrecio.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DDDDDD; -fx-border-radius: 5;");
            VBox boxPrecio = new VBox(3, new Label("Precio (Bs):"), this.txtPrecio);
            HBox.setHgrow(boxPrecio, javafx.scene.layout.Priority.ALWAYS);

            this.txtStock = new TextField();
            this.txtStock.setPromptText("Stock");
            this.txtStock.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DDDDDD; -fx-border-radius: 5;");
            this.boxStock = new VBox(3, new Label("Stock Inicial:"), this.txtStock);
            HBox.setHgrow(this.boxStock, javafx.scene.layout.Priority.ALWAYS);

            HBox filaDatos = new HBox(8, boxPrecio, this.boxStock);
            this.contenedor.getChildren().addAll(lblTitulo, filaImg, filaDatos);
        }

        void limpiar() {
            this.archivoImagen = null;
            this.urlImagenExistente = null;
            this.imgPreview.setImage(null);
            this.txtPrecio.clear();
            this.txtStock.clear();
        }
    }

    public static class DetalleRecetaUI {
        private Insumo insumo;
        private double cantidad;
        private double cantPequeno;
        private double cantMediano;
        private double cantGrande;

        public DetalleRecetaUI(Insumo i, double c) {
            this.insumo = i;
            this.cantidad = c;
            this.cantPequeno = c;
            this.cantMediano = c;
            this.cantGrande = c;
        }

        public Insumo getInsumo() { return insumo; }
        public double getCantidad() { return cantidad; }
        public String getNombreInsumo() { return insumo.getNombre(); }

        public void setCantidad(double cant) {
            this.cantidad = cant;
            this.cantPequeno = cant;
            this.cantMediano = cant;
            this.cantGrande = cant;
        }

        public double getCantidadPorTamano(String tamano) {
            if (tamano == null) return cantidad;
            return switch (tamano) {
                case "Pequeño" -> cantPequeno;
                case "Mediano" -> cantMediano;
                case "Grande"  -> cantGrande;
                default        -> cantidad;
            };
        }

        public void setCantidadPorTamano(String tamano, double val) {
            if (tamano == null) { this.cantidad = val; return; }
            switch (tamano) {
                case "Pequeño" -> this.cantPequeno = val;
                case "Mediano" -> this.cantMediano = val;
                case "Grande"  -> this.cantGrande = val;
                default        -> this.cantidad = val;
            }
        }

        public String getUnidad() {
            return (insumo != null && insumo.getUnidad() != null) ? insumo.getUnidad().trim() : "";
        }

        public String getCantidadConUnidad() {
            String num = (cantidad == Math.floor(cantidad))
                    ? String.valueOf((long) cantidad)
                    : String.valueOf(cantidad);
            String uni = getUnidad();
            return uni.isEmpty() ? num : num + " " + uni;
        }
    }

    private void cargarProductoParaEdicion(Producto p) {
        if (p == null) return;
        limpiarFormulario();
        productoEnEdicion = p;
        String nombre = p.getNombre() + (p.getTamano() != null ? " (" + p.getTamano() + ")" : "");
        if (lblTituloFormulario != null) lblTituloFormulario.setText("Editando: "+nombre);
        if (btnGuardarProducto != null) {
            btnGuardarProducto.setText("💾 ACTUALIZAR PRODUCTO");
            btnGuardarProducto.setStyle("-fx-background-color: linear-gradient(to right, #f6d365, #fda085); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-background-radius: 10; -fx-cursor: hand;");
        }
        if (hboxBotonesEdicion != null) {
            hboxBotonesEdicion.setVisible(true);
            hboxBotonesEdicion.setManaged(true);
        }

        if (productoTieneTamanoFijo(p)) {
            if (lblSubtituloTamano != null) lblSubtituloTamano.setText("Tamaño asignado (no modificable):");
            if (hboxChecksTamano != null) { hboxChecksTamano.setVisible(false); hboxChecksTamano.setManaged(false); }
            if (lblTamanoBloqueado != null) {
                lblTamanoBloqueado.setText("🔒 Tamaño fijo: " + p.getTamano());
                lblTamanoBloqueado.setVisible(true);
                lblTamanoBloqueado.setManaged(true);
            }
        } else {
            if (lblSubtituloTamano != null) lblSubtituloTamano.setText("Sin tamaño aún (puede marcar tamaños para dividirlo):");
            if (lblTamanoBloqueado != null) { lblTamanoBloqueado.setVisible(false); lblTamanoBloqueado.setManaged(false); }
            if (hboxChecksTamano != null) { hboxChecksTamano.setVisible(true); hboxChecksTamano.setManaged(true); }
        }

        txtNombre.setText(p.getNombre());
        txtPrecio.setText(String.valueOf(p.getPrecio()));
        if (cmbCategoria != null) cmbCategoria.getEditor().setText(p.getCategoria());

        archivoImagenSeleccionada = null;
        imgPreview.setImage(UtilidadesImagen.obtenerImagenOptimizada(p.getImagenURL()));
        if (lblAvisoImagenDefecto != null) {
            lblAvisoImagenDefecto.setText("ℹ️ Imagen actual cargada (sube otra solo si deseas cambiarla).");
        }

        boolean usaReceta = p.tieneReceta();
        if (chkTieneReceta != null) chkTieneReceta.setSelected(usaReceta);
        mostrarOcultarCamposRecetaStock(usaReceta);

        if (usaReceta && p.getReceta() != null && p.getReceta().getIngredientes() != null) {
            HashMap<String, Insumo> inv = App.attizos.getInventario().getInventarioInsumos();
            for (Map.Entry<String, Double> entry : p.getReceta().getIngredientes().entrySet()) {
                Insumo ins = inv.get(entry.getKey());
                if (ins != null) {
                    recetaTemporal.add(new DetalleRecetaUI(ins, entry.getValue()));
                }
            }
        } else if (txtStock != null) {
            txtStock.setText(String.valueOf((int) p.getStock()));
        }
    }

    private void configurarMenuContextualTablaMenu() {
        ContextMenu contextMenu = new ContextMenu();

        MenuItem itemEditarProducto = new MenuItem("✏ Editar producto");
        itemEditarProducto.setOnAction(e -> {
            Producto seleccionado = tablaMenu.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                cargarProductoParaEdicion(seleccionado);
            }
        });

        MenuItem itemModificarReceta = new MenuItem("🍳 Editar receta");
        itemModificarReceta.setOnAction(e -> {
            Producto seleccionado = tablaMenu.getSelectionModel().getSelectedItem();
            if (seleccionado == null) return;
            if (!seleccionado.tieneReceta()) {
                mostrarAlerta("Inválido", "El producto no tiene una receta.");
            } else {
                abrirVentanaEdicionReceta(seleccionado);
                if (productoEnEdicion != null && productoEnEdicion.getId() == seleccionado.getId()) {
                    cargarProductoParaEdicion(seleccionado);
                }
            }
        });

        contextMenu.getItems().addAll(itemEditarProducto, itemModificarReceta);

        tablaMenu.setRowFactory(tv -> {
            TableRow<Producto> row = new TableRow<>() {
                @Override
                protected void updateItem(Producto item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setStyle("");
                    } else if (!item.tieneReceta() && item.getStock() <= 0) {
                        setStyle("-fx-background-color: rgba(255, 76, 76, 0.14);");
                    } else {
                        setStyle("");
                    }
                }
            };
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    cargarProductoParaEdicion(row.getItem());
                }
            });
            row.setOnContextMenuRequested(event -> {
                if (!row.isEmpty()) {
                    tablaMenu.getSelectionModel().select(row.getItem());
                    contextMenu.show(row, event.getScreenX(), event.getScreenY());
                } else {
                    contextMenu.hide();
                }
            });
            return row;
        });
    }

    @FXML
    void actualizarRecetaExistente(ActionEvent event){
        Producto sel = tablaMenu.getSelectionModel().getSelectedItem();
        if(sel == null){ mostrarAlerta("Atención", "Seleccione un producto primero."); return; }
        if(!sel.tieneReceta()){ mostrarAlerta("Inválido", "El producto no tiene una receta."); return; }
        if(recetaTemporal.isEmpty()){ mostrarAlerta("Inválido", "La receta del producto está vacía."); return; }

        Receta receta = new Receta();
        for(DetalleRecetaUI det : recetaTemporal){
            receta.agregarIngrediente(det.getInsumo().getCodigo(), det.getCantidad());
        }
        boolean exitoDB = ApiClient.guardarRecetaEnServidor(sel.getId(), receta);
        if(exitoDB){
            sel.setReceta(receta);
            String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
            App.registrarAuditoria(operador, "Producto", sel.getNombre(), "Actualización Receta", 0, "Receta actualizada.");
            mostrarExito("Receta Actualizada", "La receta se actualizó correctamente.");
            limpiarFormulario();
        }else{
            mostrarAlerta("Error", "No se pudo actualizar la receta.");
        }
    }

    private void abrirVentanaEdicionReceta(Producto producto){
        try{
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(getClass().getResource("/fxml/EditarReceta.fxml"));
            javafx.scene.Parent root = loader.load();

            EditarRecetaController controller = loader.getController();
            controller.inicializarDatos(producto);

            javafx.stage.Stage stage = new javafx.stage.Stage();
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            stage.initStyle(javafx.stage.StageStyle.TRANSPARENT);

            javafx.scene.Scene scene = new javafx.scene.Scene(root);
            scene.setFill(javafx.scene.paint.Color.TRANSPARENT);

            stage.setScene(scene);
            stage.showAndWait();
        }catch(Exception e){
            e.printStackTrace();
            mostrarAlerta("Error", "No se pudo abrir la ventana de edición de recetas.");
        }
    }

    @FXML
    void abrirVentanaPromocion(ActionEvent event) {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(getClass().getResource("/fxml/GestorPromociones.fxml"));
            javafx.scene.Parent root = loader.load();

            javafx.stage.Stage stage = new javafx.stage.Stage();
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            stage.initStyle(javafx.stage.StageStyle.TRANSPARENT);

            javafx.scene.Scene scene = new javafx.scene.Scene(root);
            scene.setFill(javafx.scene.paint.Color.TRANSPARENT);

            stage.setScene(scene);
            stage.showAndWait();

            cargarMenu();
            tablaMenu.refresh();

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error", "No se pudo abrir el creador de promociones. Faltan archivos FXML.");
        }
    }
    private String resolverCategoriaInteligente(String catIngresada) {
        String limpia = catIngresada.trim().replaceAll("\\s+", " ");
        String normIngresada = normalizarTexto(limpia);

        // 1. Si ya existe exactamente igual (ignorando mayúsculas y tildes), reutilizarla directo
        for (String existente : cmbCategoria.getItems()) {
            if (normalizarTexto(existente).equals(normIngresada)) {
                return existente;
            }
        }

        // 2. Buscar categoría existente similar (singular/plural o error de tipeo)
        String similar = buscarCategoriaSimilar(normIngresada);
        if (similar != null) {
            boolean usarExistente = AlertaPersonalizada.mostrarConfirmacion(
                    "Categoría Similar Detectada",
                    "Ya existe la categoría \"" + similar + "\".\n\n" +
                    "¿Desea usar \"" + similar + "\" en lugar de crear \"" + limpia + "\" para evitar duplicados?"
            );
            return usarExistente ? similar : capitalizar(limpia);
        }

        // 3. Si es nueva, de una sola palabra y está en singular, sugerir plural
        String sugerenciaPlural = sugerirPlural(limpia);
        if (sugerenciaPlural != null) {
            boolean usarPlural = AlertaPersonalizada.mostrarConfirmacion(
                    "Sugerencia de Categoría",
                    "La categoría \"" + limpia + "\" es nueva y está en singular.\n\n" +
                    "¿Desea guardarla en plural como \"" + sugerenciaPlural + "\"?"
            );
            return usarPlural ? sugerenciaPlural : capitalizar(limpia);
        }

        return capitalizar(limpia);
    }

    private String buscarCategoriaSimilar(String normIngresada) {
        String mejorCoincidencia = null;
        int mejorDistancia = Integer.MAX_VALUE;

        for (String existente : cmbCategoria.getItems()) {
            String normExistente = normalizarTexto(existente);

            // Coincidencia directa singular/plural (ej: bebida <-> bebidas, postre <-> postres)
            if (sonSingularPlural(normIngresada, normExistente)) {
                return existente;
            }

            // Coincidencia por cercanía ortográfica (ej: pizas <-> pizzas, bevida <-> bebidas)
            int minLen = Math.min(normIngresada.length(), normExistente.length());
            int maxLen = Math.max(normIngresada.length(), normExistente.length());
            if (minLen >= 4) {
                int dist = distanciaLevenshtein(normIngresada, normExistente);
                int limite = (maxLen >= 6) ? 2 : 1;
                if (dist <= limite && dist < mejorDistancia) {
                    mejorDistancia = dist;
                    mejorCoincidencia = existente;
                }
            }
        }
        return mejorCoincidencia;
    }

    private boolean sonSingularPlural(String a, String b) {
        String corto = (a.length() <= b.length()) ? a : b;
        String largo = (a.length() <= b.length()) ? b : a;

        if (largo.equals(corto + "s")) return true;
        if (largo.equals(corto + "es")) return true;
        if (corto.endsWith("z") && largo.equals(corto.substring(0, corto.length() - 1) + "ces")) return true;
        return false;
    }

    private String sugerirPlural(String palabra) {
        // Solo sugerir en palabras simples (evita deformar nombres compuestos como "Comida Rápida")
        if (palabra.contains(" ") || palabra.length() < 3) return null;

        String norm = normalizarTexto(palabra);
        if (norm.endsWith("s") || norm.endsWith("x")) return null;

        String base = capitalizar(palabra);
        char ultima = norm.charAt(norm.length() - 1);

        if (ultima == 'z') {
            return base.substring(0, base.length() - 1) + "ces";
        } else if ("aeiou".indexOf(ultima) >= 0) {
            return base + "s";
        } else {
            return base + "es";
        }
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return "";
        String sinTildes = Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return sinTildes.replaceAll("\\s+", " ");
    }

    private String capitalizar(String texto) {
        if (texto == null || texto.isEmpty()) return "";
        return texto.substring(0, 1).toUpperCase() + texto.substring(1);
    }

    private int distanciaLevenshtein(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) dp[i][0] = i;
        for (int j = 0; j <= b.length(); j++) dp[0][j] = j;

        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int costo = (a.charAt(i - 1) == b.charAt(j - 1)) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + costo
                );
            }
        }
        return dp[a.length()][b.length()];
    }
}