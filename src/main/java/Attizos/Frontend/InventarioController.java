package Attizos.Frontend;

import Attizos.Backend.AI.AuditoriaLocal;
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
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class InventarioController {
    @FXML private TextArea txtAlertas;

    @FXML private TableView<Insumo> tablaInventario;
    @FXML private TableColumn<Insumo, String> colCodigo;
    @FXML private TableColumn<Insumo, String> colNombre;
    @FXML private TableColumn<Insumo, String> colCategoria;
    @FXML private TableColumn<Insumo, Double> colStock;
    @FXML private TableColumn<Insumo, String> colUnidad;
    @FXML private TableColumn<Insumo, LocalDate> colVencimiento;
    @FXML private TableColumn<Insumo, String> colExtra;
    @FXML private Button btnFiltroExtras;

    @FXML private TextField txtBuscador;
    @FXML private ComboBox<String> cmbFiltroCategoria;

    @FXML private TextField txtCodigoInsumo;
    @FXML private TextField txtCantidad;
    @FXML private DatePicker dpFechaVencimiento;
    @FXML private CheckBox chkLoteNoCaduca;
    @FXML private HBox hboxFechasRapidasLote;

    @FXML private VBox panelNotificaciones;
    @FXML private VBox vboxListaAlertas;
    @FXML private Label lblContadorAlertas;
    @FXML private Button btnFiltroTodos, btnFiltroStockBajo, btnFiltroAgotados, btnFiltroCaducidad;
    @FXML private Label lblInfoInsumoCodigo;
    private String filtroActivoTabla = "TODOS";

    private ObservableList<Insumo> masterData = FXCollections.observableArrayList();
    private FilteredList<Insumo> filteredData;

    @FXML
    public void initialize() {
        colCodigo.setCellValueFactory(new PropertyValueFactory<>("codigo"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colCategoria.setCellValueFactory(new PropertyValueFactory<>("categoria"));
        colStock.setCellFactory(column -> new TableCell<Insumo, Double>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.format("%.2f", item));
                }
            }
        });
        colStock.setCellValueFactory(new PropertyValueFactory<>("stockActual"));
        colUnidad.setCellValueFactory(new PropertyValueFactory<>("unidad"));

        colVencimiento.setCellValueFactory(new PropertyValueFactory<>("fechaVencimiento"));
        colVencimiento.setCellFactory(column -> new TableCell<Insumo, LocalDate>() {
            @Override
            protected void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else if (item.getYear() >= 2099) {
                    setText("No caduca");
                    setStyle("-fx-text-fill: #218c4e; -fx-font-weight: bold;");
                } else {
                    setText(item.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                    setStyle("-fx-text-fill: #111111;");
                }
            }
        });
        if (colExtra != null) {
            colExtra.setCellValueFactory(cellData -> {
                Insumo ins = cellData.getValue();
                if (ins != null && ins.isEsExtra()) {
                    return new javafx.beans.property.SimpleStringProperty("✨ Bs. " + String.format("%.2f", ins.getPrecioExtra()));
                }
                return new javafx.beans.property.SimpleStringProperty("-");
            });
            colExtra.setCellFactory(column -> new TableCell<Insumo, String>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                        setStyle("");
                    } else if (item.startsWith("✨")) {
                        setText(item);
                        setStyle("-fx-text-fill: #8A6400; -fx-font-weight: bold;");
                    } else {
                        setText("-");
                        setStyle("-fx-text-fill: #999999;");
                    }
                }
            });
        }

        filteredData = new FilteredList<>(masterData, p -> true);
        tablaInventario.setItems(filteredData);
        configurarTablaInteractiva();

        txtBuscador.textProperty().addListener((obs, old, newVal) -> aplicarFiltros());
        cmbFiltroCategoria.valueProperty().addListener((obs, old, newVal) -> aplicarFiltros());
        UtilidadesUI.formatearDatePicker(dpFechaVencimiento);

        if (chkLoteNoCaduca != null) {
            chkLoteNoCaduca.selectedProperty().addListener((obs, oldV, noCaduca) -> {
                actualizarControlesCaducidadLote(noCaduca);
            });
        }

        cargarDatos();
        WebSocketManager.setAccionVentasYStock(() -> {
            System.out.println("Movimiento de inventario: Actualizando tabla de inventario.");
            recargarInventarioSeguro(null);
        });

        txtCodigoInsumo.textProperty().addListener((obs, oldVal, newVal) -> {
            String codigo = (newVal != null) ? newVal.trim() : "";
            Insumo encontrado = !codigo.isEmpty()
                    ? App.attizos.getInventario().buscarInsumo(codigo)
                    : null;

            if (encontrado != null) {
                String uni = (encontrado.getUnidad() != null) ? encontrado.getUnidad() : "";
                boolean esNoCaduca = esInsumoNoPerecedero(encontrado);

                txtCantidad.setPromptText(uni.isEmpty() ? "Cantidad" : "Cant. (" + uni + ")");

                if (chkLoteNoCaduca != null) {
                    chkLoteNoCaduca.setSelected(esNoCaduca);
                } else {
                    actualizarControlesCaducidadLote(esNoCaduca);
                }

                if (lblInfoInsumoCodigo != null) {
                    String tagNoCaduca = esNoCaduca ? " • ♻️ No caduca" : "";
                    lblInfoInsumoCodigo.setText("✅ " + encontrado.getNombre() + " • Stock: " + String.format("%.2f", encontrado.getStockActual()) + " " + uni + tagNoCaduca);
                    lblInfoInsumoCodigo.setStyle("-fx-background-color: #E8F5E9; -fx-border-color: #A5D6A7; -fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 5 8; -fx-text-fill: #1B5E20; -fx-font-size: 11px; -fx-font-weight: bold;");
                    lblInfoInsumoCodigo.setVisible(true);
                    lblInfoInsumoCodigo.setManaged(true);
                }
            } else {
                txtCantidad.setPromptText("Cantidad");
                if (chkLoteNoCaduca != null) chkLoteNoCaduca.setSelected(false);
                if (lblInfoInsumoCodigo != null) {
                    if (codigo.isEmpty()) {
                        lblInfoInsumoCodigo.setVisible(false);
                        lblInfoInsumoCodigo.setManaged(false);
                    } else {
                        lblInfoInsumoCodigo.setText("❌ Código no encontrado en catálogo");
                        lblInfoInsumoCodigo.setStyle("-fx-background-color: #FFEBEE; -fx-border-color: #EF9A9A; -fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 5 8; -fx-text-fill: #B71C1C; -fx-font-size: 11px; -fx-font-weight: bold;");
                        lblInfoInsumoCodigo.setVisible(true);
                        lblInfoInsumoCodigo.setManaged(true);
                    }
                }
            }
        });
    }

    private boolean esInsumoNoPerecedero(Insumo ins) {
        return ins != null && ins.getFechaVencimiento() != null && ins.getFechaVencimiento().getYear() >= 2099;
    }

    private void actualizarControlesCaducidadLote(boolean noCaduca) {
        if (noCaduca) {
            dpFechaVencimiento.setValue(LocalDate.of(2099, 12, 31));
            dpFechaVencimiento.setDisable(true);
        } else {
            if (dpFechaVencimiento.getValue() != null && dpFechaVencimiento.getValue().getYear() >= 2099) {
                dpFechaVencimiento.setValue(null);
            }
            dpFechaVencimiento.setDisable(false);
        }
        if (hboxFechasRapidasLote != null) {
            hboxFechasRapidasLote.setVisible(!noCaduca);
            hboxFechasRapidasLote.setManaged(!noCaduca);
        }
    }

    @FXML void loteMas15Dias(ActionEvent e) { aplicarFechaRapidaLote(LocalDate.now().plusDays(15)); }
    @FXML void loteMas1Mes(ActionEvent e)   { aplicarFechaRapidaLote(LocalDate.now().plusMonths(1)); }
    @FXML void loteMas3Meses(ActionEvent e) { aplicarFechaRapidaLote(LocalDate.now().plusMonths(3)); }
    @FXML void loteMas6Meses(ActionEvent e) { aplicarFechaRapidaLote(LocalDate.now().plusMonths(6)); }

    private void aplicarFechaRapidaLote(LocalDate fecha) {
        if (chkLoteNoCaduca != null && chkLoteNoCaduca.isSelected()) {
            chkLoteNoCaduca.setSelected(false);
        }
        dpFechaVencimiento.setValue(fecha);
    }

    @FXML void filtrarExtras(ActionEvent e) { cambiarFiltroTabla("EXTRAS"); }
    @FXML void filtrarTodos(ActionEvent e) { cambiarFiltroTabla("TODOS"); }
    @FXML void filtrarStockBajo(ActionEvent e) { cambiarFiltroTabla("STOCK_BAJO"); }
    @FXML void filtrarAgotados(ActionEvent e) { cambiarFiltroTabla("AGOTADOS"); }
    @FXML void filtrarCaducidad(ActionEvent e) { cambiarFiltroTabla("CADUCIDAD"); }

    private void cambiarFiltroTabla(String modo) {
        this.filtroActivoTabla = modo;
        actualizarEstiloBotonFiltro(btnFiltroTodos, "TODOS".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroStockBajo, "STOCK_BAJO".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroAgotados, "AGOTADOS".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroCaducidad, "CADUCIDAD".equals(modo));
        actualizarEstiloBotonFiltro(btnFiltroExtras, "EXTRAS".equals(modo));
        aplicarFiltros();
    }

    private void actualizarEstiloBotonFiltro(Button btn, boolean activo) {
        if (btn == null) return;
        btn.setStyle(activo
                ? "-fx-background-color: #111111; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 15; -fx-padding: 4 12; -fx-cursor: hand;"
                : "-fx-background-color: #EFEFEF; -fx-text-fill: #333333; -fx-font-weight: bold; -fx-background-radius: 15; -fx-padding: 4 12; -fx-cursor: hand;");
    }

    private void configurarTablaInteractiva() {
        ContextMenu contextMenu = new ContextMenu();

        MenuItem itemEditar = new MenuItem("✏ Editar insumo");
        itemEditar.setOnAction(e -> {
            Insumo sel = tablaInventario.getSelectionModel().getSelectedItem();
            if (sel != null) abrirFormularioEdicionInsumo(sel);
        });

        MenuItem itemAgregarLote = new MenuItem("➕ Registrar compra / lote");
        itemAgregarLote.setOnAction(e -> {
            Insumo sel = tablaInventario.getSelectionModel().getSelectedItem();
            if (sel != null) {
                txtCodigoInsumo.setText(sel.getCodigo());
                txtCantidad.requestFocus();
            }
        });

        MenuItem itemDescontar = new MenuItem("➖ Descontar stock (Merma)");
        itemDescontar.setOnAction(e -> disminuirStock(new ActionEvent()));

        MenuItem itemLimpiarVencidos = new MenuItem("🧹 Retirar lotes caducados");
        itemLimpiarVencidos.setOnAction(e -> limpiarLotesCaducados(new ActionEvent()));

        contextMenu.getItems().addAll(itemEditar, itemAgregarLote, itemDescontar, itemLimpiarVencidos);

        tablaInventario.setRowFactory(tv -> {
            TableRow<Insumo> row = new TableRow<>() {
                @Override
                protected void updateItem(Insumo item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setStyle("");
                    } else if (item.isVencido() || item.getStockActual() <= 0) {
                        setStyle("-fx-background-color: rgba(255, 76, 76, 0.14);");
                    } else if (item.isPorVencer() || item.getStockActual() <= item.getStockMinimo()) {
                        setStyle("-fx-background-color: rgba(243, 156, 18, 0.14);");
                    } else {
                        setStyle("");
                    }
                }
            };

            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    abrirFormularioEdicionInsumo(row.getItem());
                }
            });

            row.setOnContextMenuRequested(event -> {
                if (!row.isEmpty()) {
                    tablaInventario.getSelectionModel().select(row.getItem());
                    itemLimpiarVencidos.setDisable(!row.getItem().isVencido());
                    contextMenu.show(row, event.getScreenX(), event.getScreenY());
                } else {
                    contextMenu.hide();
                }
            });
            return row;
        });
    }

    private void aplicarFiltros() {
        String busqueda = txtBuscador.getText() == null ? "" : txtBuscador.getText().toLowerCase();
        String categoria = cmbFiltroCategoria.getValue();

        filteredData.setPredicate(insumo -> {
            if ("STOCK_BAJO".equals(filtroActivoTabla) && (insumo.getStockActual() <= 0 || insumo.getStockActual() > insumo.getStockMinimo())) {
                return false;
            }
            if ("AGOTADOS".equals(filtroActivoTabla) && insumo.getStockActual() > 0) {
                return false;
            }
            if ("CADUCIDAD".equals(filtroActivoTabla) && !insumo.isVencido() && !insumo.isPorVencer()) {
                return false;
            }
            if ("EXTRAS".equals(filtroActivoTabla) && !insumo.isEsExtra()) {
                return false;
            }

            boolean coincideNombre = insumo.getNombre().toLowerCase().contains(busqueda) ||
                    insumo.getCodigo().toLowerCase().contains(busqueda);
            boolean coincideCat = (categoria == null || categoria.equals("Todas las categorías") ||
                    (insumo.getCategoria() != null && insumo.getCategoria().equals(categoria)));
            return coincideNombre && coincideCat;
        });
    }

    private void cargarDatos() {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();
        masterData.clear();
        Set<String> categoriasUnicas = new HashSet<>();
        categoriasUnicas.add("Todas las categorías");

        List<String> alertas = new ArrayList<>();
        HashMap<String, Insumo> inventarioFresco = App.attizos.getInventario().getInventarioInsumos();

        if (inventarioFresco != null && !inventarioFresco.isEmpty()) {
            for (Insumo i : inventarioFresco.values()) {
                masterData.add(i);
                if (i.getCategoria() != null && !i.getCategoria().trim().isEmpty()) {
                    categoriasUnicas.add(i.getCategoria());
                }
                if (i.isVencido()) {
                    alertas.add("❌ CADUCADO: " + i.getNombre());
                } else if (i.isPorVencer()) {
                    alertas.add("⏳ POR VENCER: " + i.getNombre() + " (" + i.getFechaVencimiento().format(DateTimeFormatter.ofPattern("dd/MM/yy")) + ")");
                }
                if (i.getStockActual() <= 0) {
                    alertas.add("🚫 AGOTADO: " + i.getNombre() + " (0 " + i.getUnidad() + ")");
                } else if (i.getStockActual() <= i.getStockMinimo()) {
                    alertas.add("📉 STOCK BAJO: " + i.getNombre() + " (Quedan " + String.format("%.2f", i.getStockActual()) + " " + i.getUnidad() + ")");
                }
            }
        }
        cmbFiltroCategoria.setItems(FXCollections.observableArrayList(categoriasUnicas));
        if (cmbFiltroCategoria.getValue() == null) cmbFiltroCategoria.setValue("Todas las categorías");

        masterData.sort(Comparator.comparing(Insumo::getCodigo));
        aplicarFiltros();
        tablaInventario.refresh();
        actualizarPanelNotificaciones(alertas);
        if (seleccionado != null) {
            for (Insumo ins : masterData) {
                if (ins.getCodigo().equals(seleccionado.getCodigo())) {
                    tablaInventario.getSelectionModel().select(ins);
                    break;
                }
            }
        }
    }

    @FXML
    void toggleNotificaciones(ActionEvent event) {
        panelNotificaciones.setVisible(!panelNotificaciones.isVisible());
    }

    private void actualizarPanelNotificaciones(List<String> alertas) {
        vboxListaAlertas.getChildren().clear();

        if (alertas.isEmpty()) {
            lblContadorAlertas.setVisible(false);
            Label lblOK = new Label("✅ Todo en orden. Stock saludable y sin caducidades cercanas.");
            lblOK.setStyle("-fx-text-fill: #218c4e; -fx-font-weight: bold; -fx-padding: 10;");
            lblOK.setWrapText(true);
            vboxListaAlertas.getChildren().add(lblOK);
        } else {
            lblContadorAlertas.setVisible(true);
            lblContadorAlertas.setText(String.valueOf(alertas.size()));

            for (String textoAlerta : alertas) {
                Label lblItem = new Label(textoAlerta);
                lblItem.setWrapText(true);
                lblItem.setMaxWidth(Double.MAX_VALUE);

                if (textoAlerta.contains("CADUCADO") || textoAlerta.contains("AGOTADO")) {
                    lblItem.setStyle("-fx-background-color: rgba(255, 76, 76, 0.1); -fx-border-color: #ff4c4c; -fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 8; -fx-text-fill: #ff4c4c; -fx-font-weight: bold;");
                } else if (textoAlerta.contains("POR VENCER")) {
                    lblItem.setStyle("-fx-background-color: rgba(243, 156, 18, 0.1); -fx-border-color: #f39c12; -fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 8; -fx-text-fill: #f39c12; -fx-font-weight: bold;");
                } else {
                    lblItem.setStyle("-fx-background-color: rgba(0, 210, 255, 0.1); -fx-border-color: #00d2ff; -fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 8; -fx-text-fill: #008eb3; -fx-font-weight: bold;");
                }

                vboxListaAlertas.getChildren().add(lblItem);
            }
        }
    }

    @FXML
    void registrarIngreso(ActionEvent event) {
        String codigoBase = txtCodigoInsumo.getText().trim();
        String cantTexto = txtCantidad.getText().trim();

        if (codigoBase.isEmpty() || cantTexto.isEmpty()) {
            mostrarAlerta("Datos incompletos", "Por favor ingrese código y cantidad.");
            return;
        }

        try {
            double cantidad = Double.parseDouble(cantTexto.replace(",", "."));
            if (cantidad <= 0) {
                mostrarAlerta("Error", "La cantidad debe ser mayor a 0.");
                return;
            }
            Inventario inv = App.attizos.getInventario();
            Insumo insumoBase = inv.buscarInsumo(codigoBase);

            if (insumoBase == null) {
                mostrarAlerta("Insumo no encontrado", "El código base '" + codigoBase + "' no existe en el catálogo.");
                return;
            }

            boolean esNoCaduca = (chkLoteNoCaduca != null && chkLoteNoCaduca.isSelected())
                    || esInsumoNoPerecedero(insumoBase);
            LocalDate nuevaFecha = esNoCaduca ? LocalDate.of(2099, 12, 31) : dpFechaVencimiento.getValue();

            if (nuevaFecha == null) {
                mostrarAlerta("Datos incompletos", "Por favor seleccione la fecha de caducidad (o marque 'No caduca').");
                return;
            }
            if (nuevaFecha.isBefore(LocalDate.now())) {
                mostrarAlerta("Fecha inválida", "No se puede registrar un lote con fecha vencida.");
                return;
            }

            long diasFaltantes = ChronoUnit.DAYS.between(LocalDate.now(), nuevaFecha);
            String veredictoLocal = AuditoriaLocal.auditarIngreso(
                    insumoBase.getNombre(), insumoBase.getCategoria(), cantidad, insumoBase.getUnidad(), diasFaltantes
            );
            if (veredictoLocal.startsWith("ALERTA:")) {
                boolean forzarGuardado = AlertaPersonalizada.mostrarConfirmacion("Auditoría de Inventario", veredictoLocal + "\n\n¿Estás seguro de registrar este lote?");
                if (!forzarGuardado) return;
            }

            final LocalDate fechaFinal = nuevaFecha;
            DialogoPersonalizado.mostrarDialogo("Costo de Compra", "Registro de Gasto: " + cantidad + " " + insumoBase.getUnidad() + " de " + insumoBase.getNombre(), "Ingrese el costo total pagado en Bs:", "0.00")
                    .ifPresent(costoStr -> {
                        try {
                            double costo = Double.parseDouble(costoStr.replace(",", "."));
                            if (costo < 0) {
                                mostrarAlerta("Error", "El costo no puede ser negativo");
                                return;
                            }
                            boolean exitoDB = ApiClient.registrarLoteEnServidor(codigoBase, cantidad, costo, fechaFinal);
                            if (exitoDB) {
                                if (costo > 0) {
                                    ApiClient.registrarEgresoEnServidor(
                                            "Compra Insumo: " + insumoBase.getNombre() + " (" + cantidad + " " + insumoBase.getUnidad() + ")",
                                            costo
                                    );
                                }
                                String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                                App.registrarAuditoria(operador, "Insumo", insumoBase.getNombre(), "Ingreso Lote", cantidad, "Ingreso de nuevo lote. Costo: " + costo);

                                recargarInventarioSeguro(() -> {
                                    txtCodigoInsumo.clear();
                                    txtCantidad.clear();
                                    if (chkLoteNoCaduca != null) chkLoteNoCaduca.setSelected(false);
                                    dpFechaVencimiento.setValue(null);
                                    dpFechaVencimiento.setDisable(false);
                                    mostrarExito("Lote Registrado", "El stock ha sido sumado correctamente en la Base de Datos.");
                                });
                            } else {
                                mostrarAlerta("Error", "No se pudo registrar el lote.");
                            }
                        } catch (NumberFormatException e) {
                            mostrarAlerta("Error de Costo", "El costo ingresado no es un número válido.");
                        }
                    });
        } catch (Exception e) {
            mostrarAlerta("Error", "Error al procesar la solicitud. " + e.getMessage());
        }
    }

    @FXML
    void disminuirStock(ActionEvent event) {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            mostrarAlerta("Selección requerida", "Seleccione un insumo de la tabla.");
            return;
        }
        if (seleccionado.getStockActual() <= 0) {
            mostrarAlerta("Sin Stock", "El insumo ya tiene 0 " + seleccionado.getUnidad() + " en todos sus lotes.");
            return;
        }

        String uni = seleccionado.getUnidad() != null ? seleccionado.getUnidad() : "und";
        String stockFmt = String.format("%.2f", seleccionado.getStockActual());

        DialogoPersonalizado.mostrarDialogo(
                "Descontar Stock (FEFO)",
                "Insumo: " + seleccionado.getNombre() + " (Disponible: " + stockFmt + " " + uni + ")",
                "Ingrese la cantidad a descontar en " + uni + ":",
                "1"
        ).ifPresent(cantStr -> {
            try {
                double cantDescontar = Double.parseDouble(cantStr.trim().replace(",", "."));
                if (cantDescontar <= 0) {
                    mostrarAlerta("Error", "La cantidad debe ser mayor a 0.");
                    return;
                }
                if (cantDescontar > seleccionado.getStockActual() + 0.0001) {
                    mostrarAlerta("Stock Insuficiente", "No puede descontar más de " + stockFmt + " " + uni + ".");
                    return;
                }

                DialogoPersonalizado.mostrarDialogo(
                        "Justificación de Merma / Ajuste",
                        "Descontando " + cantDescontar + " " + uni + " de: " + seleccionado.getNombre(),
                        "Describa el motivo (Ej: Caducado, Dañado, Consumo interno):",
                        ""
                ).ifPresent(motivo -> {
                    if (motivo.trim().isEmpty()) {
                        mostrarAlerta("Obligatorio", "Debe ingresar una explicación válida para los reportes de almacén.");
                        return;
                    }

                    boolean descuentoExitoso = ApiClient.descontarStockFEFOEnServidor(seleccionado.getCodigo(), cantDescontar);
                    if (descuentoExitoso) {
                        String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                        App.registrarAuditoria(operador, "Insumo", seleccionado.getNombre(),
                                "Ajuste Stock (-" + cantDescontar + " " + uni + ")", cantDescontar, "Merma FEFO: " + motivo);

                        recargarInventarioSeguro(() -> {
                            txtCodigoInsumo.clear();
                            txtCantidad.clear();
                            dpFechaVencimiento.setValue(null);

                            Insumo actualizado = App.attizos.getInventario().buscarInsumo(seleccionado.getCodigo());
                            if (actualizado != null && actualizado.getStockActual() > 0) {
                                mostrarExito("Ajuste Realizado",
                                        "Se descontaron " + cantDescontar + " " + uni + " bajo FEFO.\nQuedan: " +
                                        String.format("%.2f", actualizado.getStockActual()) + " " + uni);
                                if (actualizado.getStockActual() <= actualizado.getStockMinimo()) {
                                    mostrarAlerta("⚠ Stock Crítico", "El insumo bajó a niveles críticos. ¡Es momento de reabastecer!");
                                }
                            } else {
                                mostrarExito("Insumo Agotado",
                                        "El stock llegó a cero en todos los lotes. El catálogo sigue activo.\nMotivo: " + motivo);
                            }
                        });
                    } else {
                        mostrarAlerta("Error", "No se pudo descontar el stock en el servidor.");
                    }
                });
            } catch (NumberFormatException e) {
                mostrarAlerta("Error", "Ingrese una cantidad numérica válida (Ej: 0.5 o 2).");
            }
        });
    }

    @FXML
    void eliminarInsumo(ActionEvent event) {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            mostrarAlerta("Selección requerida", "Seleccione el insumo a eliminar.");
            return;
        }

        DialogoPersonalizado.mostrarDialogo("Eliminar Lote / Insumo", "ATENCIÓN: Va a eliminar completamente '" + seleccionado.getCodigo() + "'", "Explique el motivo de la eliminación:", "")
                .ifPresent(motivo -> {
                    if (motivo.trim().isEmpty()) {
                        mostrarAlerta("Obligatorio", "Es obligatorio dejar un registro del porqué se elimina información del sistema.");
                    } else {
                        new Thread(() -> {
                            boolean eliminadoDB = ApiClient.inactivarInsumoEnServidor(seleccionado.getCodigo());
                            Platform.runLater(() -> {
                                if (eliminadoDB) {
                                    App.attizos.getInventario().getInventarioInsumos().remove(seleccionado.getCodigo());
                                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                                    App.registrarAuditoria(operador, "Insumo", seleccionado.getNombre(), "Eliminación", seleccionado.getStockActual(), "Eliminación del sistema. Motivo: " + motivo);
                                    new Thread(() -> {
                                        ConexionSQLite.subirAuditoriaPendiente();
                                        ConexionSQLite.sincronizarInsumos();
                                    }).start();
                                    mostrarExito("Insumo Eliminado", "El registro ha sido eliminado del sistema.\nMotivo guardado: " + motivo);
                                    cargarDatos();
                                } else {
                                    mostrarAlerta("Error", "No se pudo eliminar el insumo en el servidor.");
                                }
                            });
                        }).start();
                    }
                });
    }

    @FXML
    void abrirFormularioNuevoInsumo(ActionEvent event) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource("/fxml/FormularioNuevoInsumo.fxml"));
            Stage stage = new Stage();
            Scene scene = new Scene(root);

            scene.setFill(Color.TRANSPARENT);
            stage.initStyle(StageStyle.TRANSPARENT);
            stage.setScene(scene);
            stage.setTitle("Registrar Insumo");
            stage.setResizable(false);

            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();

            cargarDatos();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    void editarInsumoSeleccionado(ActionEvent event) {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            mostrarAlerta("Selección requerida", "Seleccione un insumo de la tabla para editar.");
            return;
        }
        abrirFormularioEdicionInsumo(seleccionado);
    }

    @FXML
    void cargarSeleccionadoEnLote(ActionEvent event) {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            mostrarAlerta("Selección requerida", "Seleccione un insumo de la tabla primero.");
            return;
        }
        txtCodigoInsumo.setText(seleccionado.getCodigo());
        txtCantidad.requestFocus();
    }

    private void abrirFormularioEdicionInsumo(Insumo insumo) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/FormularioNuevoInsumo.fxml"));
            Parent root = loader.load();

            FormularioNuevoInsumoController controller = loader.getController();
            controller.cargarInsumoParaEdicion(insumo);

            Stage stage = new Stage();
            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);
            stage.initStyle(StageStyle.TRANSPARENT);
            stage.setScene(scene);
            stage.setTitle("Editar Insumo");
            stage.setResizable(false);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();

            cargarDatos();
        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error", "No se pudo abrir el formulario de edición: " + e.getMessage());
        }
    }

    private void mostrarAlerta(String titulo, String mensaje) {
        AlertaPersonalizada.mostrarAlerta(titulo, mensaje, Alert.AlertType.WARNING);
    }

    private void mostrarExito(String titulo, String mensaje) {
        AlertaPersonalizada.mostrarAlerta(titulo, mensaje, Alert.AlertType.INFORMATION);
    }

    @FXML
    void limpiarLotesCaducados(ActionEvent event) {
        Insumo seleccionado = tablaInventario.getSelectionModel().getSelectedItem();

        if (seleccionado == null) {
            mostrarAlerta("Selección requerida", "Seleccione un insumo de la tabla.");
            return;
        }
        if (!seleccionado.isVencido()) {
            mostrarExito("Todo en orden", "El insumo '" + seleccionado.getNombre() + "' no tiene lotes caducados actualmente.");
            return;
        }
        DialogoPersonalizado.mostrarDialogo(
                "Retirar Merma por Caducidad",
                "Limpieza de lotes vencidos de: " + seleccionado.getNombre(),
                "Escriba una justificación para los reportes de almacén:",
                "Retiro por fecha de vencimiento superada"
        ).ifPresent(motivo -> {
            if (motivo.trim().isEmpty()) {
                mostrarAlerta("Obligatorio", "Debe ingresar una justificación válida para retirar la merma.");
            } else {
                double retirado = ApiClient.darDeBajaLotesVencidosEnServidor(seleccionado.getCodigo());

                if (retirado > 0) {
                    String operador = (App.usuarioLogueado != null) ? App.usuarioLogueado.getUsername() : "Admin";
                    App.registrarAuditoria(operador, "Insumo", seleccionado.getNombre(), "Merma por Caducidad", retirado, "Limpieza manual: " + motivo);
                    recargarInventarioSeguro(() -> mostrarExito("Limpieza Exitosa", "Se retiraron " + retirado + " " + seleccionado.getUnidad() + " caducados.\nLos lotes frescos siguen intactos en el inventario."));
                } else {
                    mostrarAlerta("Error", "No se pudo realizar la limpieza en la base de datos.");
                }
            }
        });
    }

    private void recargarInventarioSeguro(Runnable alTerminarEnUI) {
        new Thread(() -> {
            ConexionSQLite.subirAuditoriaPendiente();
            ConexionSQLite.sincronizarInsumos();
            HashMap<String, Insumo> frescoLocal = ConexionSQLite.obtenerInventarioLocal();

            Platform.runLater(() -> {
                if (frescoLocal != null && !frescoLocal.isEmpty()) {
                    App.attizos.getInventario().getInventarioInsumos().clear();
                    App.attizos.getInventario().getInventarioInsumos().putAll(frescoLocal);
                }
                cargarDatos();
                if (alTerminarEnUI != null) {
                    alTerminarEnUI.run();
                }
            });
        }).start();
    }
}