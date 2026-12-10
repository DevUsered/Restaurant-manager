package Attizos.Frontend;

import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.App;
import Attizos.Backend.Attizos.DetalleCombo;
import Attizos.Backend.Attizos.Producto;
import Attizos.Backend.Attizos.Promocion;
import Attizos.Backend.Database.ConexionSQLite;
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
import javafx.scene.layout.AnchorPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.File;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class GestorPromocionesController {

    @FXML private AnchorPane rootPane;

    @FXML private TableView<Promocion> tablaPromos;
    @FXML private TableColumn<Promocion, Integer> colId;
    @FXML private TableColumn<Promocion, String> colNombrePromo, colInicio, colFin, colEstado, colDias;
    @FXML private TableColumn<Promocion, Double> colPrecio;

    @FXML private Label lblTituloFormulario;
    @FXML private TextField txtNombre, txtPrecio, txtCantidad;
    @FXML private DatePicker dpInicio, dpFin;
    @FXML private ComboBox<Producto> cmbProductosMenu;
    @FXML private ImageView imgPreview;
    @FXML private Button btnAgregarAlCombo;

    @FXML private TableView<DetalleCombo> tablaContenido;
    @FXML private TableColumn<DetalleCombo, String> colCProducto;
    @FXML private TableColumn<DetalleCombo, Integer> colCCantidad;
    @FXML private CheckBox chkLunes, chkMartes, chkMiercoles, chkJueves, chkViernes, chkSabado, chkDomingo;
    private CheckBox[] checksDias;
    private boolean isMaximized = false;
    private double widthNormal, heightNormal, xNormal, yNormal;

    private ObservableList<Promocion> listaPromosVisibles = FXCollections.observableArrayList();
    private ObservableList<DetalleCombo> detallesTemporales = FXCollections.observableArrayList();

    private ObservableList<Producto> masterMenu = FXCollections.observableArrayList();
    private FilteredList<Producto> filteredMenu;

    private File archivoImagenSeleccionada;
    private Promocion promoEnEdicion = null;
    private double xOffset = 0, yOffset = 0;

    @FXML
    public void initialize() {
        checksDias = new CheckBox[]{chkLunes, chkMartes, chkMiercoles, chkJueves, chkViernes, chkSabado, chkDomingo};
        configurarArrastreVentana();
        estilizarControles();
        configurarTablas();
        cargarDatos();
        configurarBuscadorInteligente();
        configurarMenuContextualContenido();
        WebSocketManager.setAccionMenu(() -> {
            new Thread(() -> {
                App.sincronizarDatosDesdeServidor();
                Platform.runLater(() -> {
                    cargarDatos();
                    tablaPromos.refresh();
                    System.out.println("Tabla actualizada...");
                });
            }).start();
        });
    }

    private void estilizarControles() {
        String estiloTextoOscuro = "-fx-text-fill: #111111; -fx-font-weight: bold;";

        txtCantidad.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DDDDDD; -fx-border-radius: 5; -fx-padding: 8; -fx-prompt-text-fill: #999999; " + estiloTextoOscuro);
        dpInicio.getEditor().setStyle(estiloTextoOscuro + " -fx-background-color: #FFFFFF;");
        dpFin.getEditor().setStyle(estiloTextoOscuro + " -fx-background-color: #FFFFFF;");
        cmbProductosMenu.getEditor().setStyle(estiloTextoOscuro + " -fx-background-color: transparent; -fx-prompt-text-fill: #999999;");
    }

    private void configurarBuscadorInteligente() {
        cmbProductosMenu.setConverter(new StringConverter<Producto>() {
            @Override
            public String toString(Producto p) {
                return p == null ? "" : p.getNombreConTamano();
            }

            @Override
            public Producto fromString(String string) {
                if (string == null || string.trim().isEmpty()) return null;
                return masterMenu.stream()
                        .filter(p -> p.getNombreConTamano().equalsIgnoreCase(string.trim()))
                        .findFirst().orElse(null);
            }
        });

        cmbProductosMenu.getEditor().textProperty().addListener((obs, oldVal, newVal) -> {
            Producto seleccionado = cmbProductosMenu.getSelectionModel().getSelectedItem();
            if (seleccionado != null && seleccionado.getNombreConTamano().equals(newVal)) return;

            String filtro = newVal == null ? "" : normalizarTexto(newVal);
            filteredMenu.setPredicate(producto -> {
                if (filtro.isEmpty()) return true;
                return normalizarTexto(producto.getNombreConTamano()).contains(filtro);
            });

            if (newVal != null && !newVal.isEmpty() && !cmbProductosMenu.isShowing()) {
                cmbProductosMenu.show();
            }
        });

        cmbProductosMenu.getEditor().setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.UP) {
                if (!cmbProductosMenu.isShowing()) cmbProductosMenu.show();
            } else if (e.getCode() == KeyCode.ENTER) {
                if (cmbProductosMenu.getValue() == null && !filteredMenu.isEmpty()) {
                    cmbProductosMenu.getSelectionModel().select(filteredMenu.get(0));
                }
                if (cmbProductosMenu.getValue() != null) {
                    txtCantidad.requestFocus();
                }
            }
        });
        cmbProductosMenu.setOnAction(e -> {
            if (cmbProductosMenu.getValue() != null) {
                txtCantidad.requestFocus();
            }
        });

        txtNombre.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) txtPrecio.requestFocus(); });
        txtPrecio.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) cmbProductosMenu.requestFocus(); });

        txtCantidad.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                btnAgregarAlCombo.fire();
            }
        });
    }

    private void configurarArrastreVentana() {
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

    private void configurarTablas() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colNombrePromo.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precio"));
        colEstado.setCellValueFactory(new PropertyValueFactory<>("estado"));
        colInicio.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFechaInicio() != null ? c.getValue().getFechaInicio().toString() : "Siempre"));
        colFin.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFechaFin() != null ? c.getValue().getFechaFin().toString() : "Indefinido"));
        colDias.setCellValueFactory(c -> new SimpleStringProperty(convertirNumerosADias(c.getValue().getDiasValidos())));
        tablaPromos.setItems(listaPromosVisibles);

        colCProducto.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getProducto().getNombreConTamano()));
        colCCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        tablaContenido.setItems(detallesTemporales);

        filteredMenu = new FilteredList<>(masterMenu, p -> true);
        cmbProductosMenu.setItems(filteredMenu);

        cmbProductosMenu.setCellFactory(lv -> new ListCell<Producto>() {
            @Override
            protected void updateItem(Producto item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("-fx-background-color: transparent;");
                } else {
                    setText(item.getNombreConTamano() + "  (Bs. " + String.format("%.2f", item.getPrecio()) + ")");
                    setStyle("-fx-text-fill: #111111; -fx-font-weight: bold;");
                }
            }
        });
    }

    private void configurarMenuContextualContenido() {
        ContextMenu contextMenu = new ContextMenu();
        MenuItem itemEliminar = new MenuItem("🗑 Quitar del Combo");
        itemEliminar.setOnAction(e -> {
            DetalleCombo seleccionado = tablaContenido.getSelectionModel().getSelectedItem();
            if (seleccionado != null) detallesTemporales.remove(seleccionado);
        });
        contextMenu.getItems().add(itemEliminar);
        tablaContenido.setContextMenu(contextMenu);
    }

    private void cargarDatos() {
        listaPromosVisibles.clear();
        masterMenu.clear();

        for (Promocion promo : App.attizos.getPromocionesActivas()) {
            if (promo.getEstado() != null && promo.getEstado().equals("Activo")) {
                listaPromosVisibles.add(promo);
            }
        }
        if (App.attizos.getMenu() != null) {
            List<Producto> activos = new ArrayList<>();
            for (Producto p : App.attizos.getMenu()) {
                if (p.getEstado() != null && p.getEstado().equals("Activo") && !p.getCategoria().equalsIgnoreCase("Promocion")) {
                    activos.add(p);
                }
            }
            activos.sort(Comparator
                    .comparing(Producto::getNombre, String.CASE_INSENSITIVE_ORDER)
                    .thenComparingInt(p -> ordenTamano(p.getTamano())));
            masterMenu.addAll(activos);
        }
    }

    private int ordenTamano(String tamano) {
        if (tamano == null || tamano.trim().isEmpty()) return 0;
        return switch (normalizarTexto(tamano)) {
            case "pequeno" -> 1;
            case "mediano" -> 2;
            case "grande" -> 3;
            default -> 4;
        };
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ");
    }

    @FXML
    void seleccionarImagen(ActionEvent event) {
        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg"));
        archivoImagenSeleccionada = fc.showOpenDialog(null);
        if (archivoImagenSeleccionada != null) {
            imgPreview.setImage(new Image(archivoImagenSeleccionada.toURI().toString()));
        }
    }

    @FXML
    void agregarAlCombo(ActionEvent event) {
        Producto seleccionado = cmbProductosMenu.getValue();
        String cantStr = txtCantidad.getText().trim();

        if (seleccionado == null || cantStr.isEmpty()) {
            AlertaPersonalizada.mostrarAlerta("Atención", "Seleccione un producto y digite la cantidad.", Alert.AlertType.WARNING);
            return;
        }

        try {
            int cantidad = Integer.parseInt(cantStr);
            if (cantidad <= 0) throw new NumberFormatException();

            boolean existe = false;
            for (DetalleCombo d : detallesTemporales) {
                if (d.getProducto().getId() == seleccionado.getId()) {
                    d.setCantidad(d.getCantidad() + cantidad);
                    existe = true;
                    break;
                }
            }
            if (!existe) detallesTemporales.add(new DetalleCombo(seleccionado, cantidad));

            tablaContenido.refresh();

            cmbProductosMenu.getSelectionModel().clearSelection();
            cmbProductosMenu.getEditor().clear();
            txtCantidad.clear();
            cmbProductosMenu.requestFocus();

        } catch (NumberFormatException e) {
            AlertaPersonalizada.mostrarAlerta("Error", "La cantidad debe ser un número entero válido.", Alert.AlertType.ERROR);
        }
    }

    @FXML
    void guardarPromocion(ActionEvent event) {
        try {
            String nombre = txtNombre.getText().trim();
            if (nombre.isEmpty()) { AlertaPersonalizada.mostrarAlerta("Error", "Ingrese nombre del combo.", Alert.AlertType.WARNING); return; }

            double precio = Double.parseDouble(txtPrecio.getText().replace(",", "."));
            if (precio <= 0) { AlertaPersonalizada.mostrarAlerta("Error", "Precio inválido.", Alert.AlertType.WARNING); return; }

            if (detallesTemporales.isEmpty()) {
                AlertaPersonalizada.mostrarAlerta("Error", "El combo debe tener al menos un producto.", Alert.AlertType.WARNING);
                return;
            }

            String nombreImg = "default.png";
            if (archivoImagenSeleccionada != null) {
                nombreImg = UtilidadesImagen.guardarImagenLocal(archivoImagenSeleccionada, nombre);
            } else if (promoEnEdicion != null) {
                nombreImg = promoEnEdicion.getImagenURL();
            } else {
                java.util.Optional<String> resultado = DialogoPersonalizado.mostrarDialogo(
                        "Confirmar Imagen",
                        "No se ha seleccionado ninguna portada para el combo.",
                        "¿Está seguro de que desea guardar el combo con la imagen por defecto?",
                        "Sí, usar por defecto"
                );
                if (resultado.isEmpty()) return;
            }

            LocalDate inicio = dpInicio.getValue();
            LocalDate fin = dpFin.getValue();
            if (inicio != null && fin != null && inicio.isAfter(fin)) {
                AlertaPersonalizada.mostrarAlerta("Error", "La fecha de inicio debe ser anterior a la fecha de fin.", Alert.AlertType.WARNING);
                return;
            }

            Promocion promoAGuardar = new Promocion(promoEnEdicion == null ? 0 : promoEnEdicion.getId(), nombre, precio, nombreImg, inicio, fin);
            for (DetalleCombo dc : detallesTemporales) {
                promoAGuardar.agregarProducto(dc.getProducto(), dc.getCantidad());
            }
            StringBuilder diasSeleccionados = new StringBuilder();
            for (int i = 0; i < checksDias.length; i++) {
                if (checksDias[i].isSelected()) {
                    diasSeleccionados.append(i + 1).append(",");
                }
            }
            String dias = diasSeleccionados.length() > 0 ? diasSeleccionados.substring(0, diasSeleccionados.length() - 1) : "Todos";
            promoAGuardar.setDiasValidos(dias);

            String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";

            if (promoEnEdicion == null) {
                boolean guardar = ApiClient.guardarPromocionEnServidor(promoAGuardar);
                if (guardar) {
                    App.attizos.getPromocionesActivas().add(promoAGuardar);
                    App.registrarAuditoria(operador, "Promociones", nombre, "Creación", 0, "Nueva promoción a Bs." + precio);
                    AlertaPersonalizada.mostrarAlerta("Éxito", "Promoción creada correctamente.", Alert.AlertType.INFORMATION);
                }
            } else {
                if (actualizarPromocionEnBaseDeDatos(promoAGuardar)) {
                    promoEnEdicion.setNombre(nombre);
                    promoEnEdicion.setPrecio(precio);
                    promoEnEdicion.setFechaInicio(inicio);
                    promoEnEdicion.setFechaFin(fin);
                    promoEnEdicion.setImagenURL(nombreImg);
                    promoEnEdicion.setDiasValidos(dias);
                    promoEnEdicion.getProductosCombo().clear();
                    promoEnEdicion.getProductosCombo().addAll(detallesTemporales);

                    App.registrarAuditoria(operador, "Promociones", nombre, "Edición", 0, "Promoción modificada.");
                    AlertaPersonalizada.mostrarAlerta("Éxito", "Promoción actualizada.", Alert.AlertType.INFORMATION);
                }
            }
            new Thread(() -> {
                ConexionSQLite.subirAuditoriaPendiente();
                ConexionSQLite.sincronizarDetallesCombo();
            }).start();
            cargarDatos();
            limpiarFormulario();

        } catch (NumberFormatException e) {
            AlertaPersonalizada.mostrarAlerta("Error", "El precio debe ser numérico.", Alert.AlertType.ERROR);
        }
    }

    private boolean actualizarPromocionEnBaseDeDatos(Promocion promo) {
        return ApiClient.actualizarPromocionServidor(promo);
    }

    @FXML
    void cargarParaEditar(ActionEvent event) {
        Promocion sel = tablaPromos.getSelectionModel().getSelectedItem();
        if (sel == null) { AlertaPersonalizada.mostrarAlerta("Atención", "Seleccione una promoción.", Alert.AlertType.WARNING); return; }

        promoEnEdicion = sel;
        lblTituloFormulario.setText("Editando: " + sel.getNombre());
        txtNombre.setText(sel.getNombre());
        txtPrecio.setText(String.valueOf(sel.getPrecio()));
        dpInicio.setValue(sel.getFechaInicio());
        dpFin.setValue(sel.getFechaFin());
        for (CheckBox c : checksDias) c.setSelected(false);
        if (sel.getDiasValidos() != null && !sel.getDiasValidos().equals("Todos")) {
            String[] diasArr = sel.getDiasValidos().split(",");
            for (String d : diasArr) {
                try {
                    int index = Integer.parseInt(d) - 1;
                    if (index >= 0 && index < checksDias.length) {
                        checksDias[index].setSelected(true);
                    }
                } catch (NumberFormatException e) {}
            }
        }

        detallesTemporales.clear();
        detallesTemporales.addAll(sel.getProductosCombo());

        String imgPath = sel.getImagenURL();
        if (imgPath != null && !imgPath.equals("default.png")) {
            File file = new File(System.getenv("APPDATA") + "\\Attizos\\Imagenes\\" + imgPath);
            if (file.exists()) imgPreview.setImage(new Image(file.toURI().toString()));
        }
    }

    @FXML
    void terminarPromocion(ActionEvent event) {
        Promocion sel = tablaPromos.getSelectionModel().getSelectedItem();
        if (sel == null) return;

        String nuevoEstado = sel.getEstado().equals("Activo") ? "Inactivo" : "Activo";
        sel.setEstado(nuevoEstado);
        boolean actualizar = ApiClient.actualizarProductoEnServidor(sel);
        if (actualizar) {
            String op = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
            App.registrarAuditoria(op, "Promociones", sel.getNombre(), "Cambio Estado", 0, "Estado cambiado a: " + nuevoEstado);
            new Thread(() -> {
                ConexionSQLite.subirAuditoriaPendiente();
                ConexionSQLite.sincronizarDetallesCombo();
            }).start();
            cargarDatos();
            tablaPromos.refresh();
        }
    }

    @FXML
    void eliminarPromocion(ActionEvent event) {
        Promocion sel = tablaPromos.getSelectionModel().getSelectedItem();
        if (sel == null) return;

        DialogoPersonalizado.mostrarDialogo("Eliminar Promo", "Borrando: " + sel.getNombre(), "Motivo de la eliminación:", "")
                .ifPresent(motivo -> {
                    if (motivo.isEmpty()) {
                        AlertaPersonalizada.mostrarAlerta("Error", "Debe justificar la eliminación.", Alert.AlertType.WARNING);
                    } else if (ApiClient.inactivarProductoEnServidor(sel.getId())) {
                        App.attizos.getPromocionesActivas().remove(sel);

                        String op = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                        App.registrarAuditoria(op, "Promociones", sel.getNombre(), "Eliminación", 0, "Motivo: " + motivo);
                        new Thread(() -> {
                            ConexionSQLite.subirAuditoriaPendiente();
                            ConexionSQLite.sincronizarDetallesCombo();
                        }).start();
                        cargarDatos();
                        AlertaPersonalizada.mostrarAlerta("Eliminado", "Promoción eliminada con éxito.", Alert.AlertType.INFORMATION);
                    }
                });
    }

    @FXML
    void limpiarFormularioAction(ActionEvent event) {
        limpiarFormulario();
    }

    private void limpiarFormulario() {
        promoEnEdicion = null;
        lblTituloFormulario.setText("Crear Nuevo Combo");
        txtNombre.clear();
        txtPrecio.clear();
        cmbProductosMenu.getSelectionModel().clearSelection();
        cmbProductosMenu.getEditor().clear();
        txtCantidad.clear();
        dpInicio.setValue(null);
        dpFin.setValue(null);
        imgPreview.setImage(null);
        archivoImagenSeleccionada = null;
        detallesTemporales.clear();
        if (checksDias != null) {
            for (CheckBox c : checksDias) {
                c.setSelected(false);
            }
        }
    }

    @FXML
    void cerrarVentana(ActionEvent event) {
        Stage stage = (Stage) rootPane.getScene().getWindow();
        stage.close();
    }

    private String convertirNumerosADias(String diasValidos) {
        if (diasValidos.equals("Todos") || diasValidos.trim().isEmpty()) {
            return "Todos";
        }
        String[] mapeo = {"", "Lu", "Ma", "Mi", "Ju", "Vi", "Sá", "Do"};
        String[] nums = diasValidos.split(",");
        List<String> nombres = new ArrayList<>();
        for (String n : nums) {
            try {
                int idx = Integer.parseInt(n.trim());
                if (idx >= 1 && idx <= 7) nombres.add(mapeo[idx]);
            } catch (Exception e) {}
        }
        return String.join(",", nombres);
    }

    @FXML
    void maximizarVentana(ActionEvent event) {
        Stage stage = (Stage) rootPane.getScene().getWindow();
        Button btn = (Button) event.getSource();
        if (isMaximized) {
            stage.setWidth(widthNormal);
            stage.setHeight(heightNormal);
            stage.setX(xNormal);
            stage.setY(yNormal);
            isMaximized = false;
            btn.setText("🗖");
        } else {
            widthNormal = stage.getWidth();
            heightNormal = stage.getHeight();
            xNormal = stage.getX();
            yNormal = stage.getY();
            javafx.geometry.Rectangle2D bounds = javafx.stage.Screen.getPrimary().getVisualBounds();
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
            isMaximized = true;

            btn.setText("🗗");
        }
    }
}