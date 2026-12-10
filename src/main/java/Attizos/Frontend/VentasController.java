package Attizos.Frontend;

import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.*;
import Attizos.Backend.Database.ConexionSQLite;
import Attizos.Frontend.Cobros.CobroQRController;
import Attizos.Frontend.Config.ConfigurationApp;
import Attizos.Frontend.Network.WebSocketManager;
import Attizos.Frontend.utils.ImpresoraTermica;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;

public class VentasController {
    @FXML private TextField tfBuscar;
    @FXML private TextField tfNombreCli;
    @FXML private TextField tfObservaciones;
    @FXML private HBox hBCategoria;
    @FXML private FlowPane flPProductos;
    @FXML private VBox vBoxCarrito;
    @FXML private Label lblTotal;
    @FXML private ScrollPane sPCategoria;

    private Factura facturaActual;
    private String categoriaActiva = "Todos";
    private DetalleFactura detalleSeleccionadoEnCarrito;

    private ArrayList<Producto> menuRAM;
    private HashMap<String, Insumo> inventarioFrescoBD;
    private volatile boolean procesandoVenta = false;
    private static final ObjectMapper jsonMapper = new ObjectMapper();
    private final List<String> categoriasDisponibles = new ArrayList<>();
    private final Map<String, Button> botonesCategoria = new LinkedHashMap<>();
    private final List<TarjetaCatalogoRef> tarjetasVisibles = new ArrayList<>();
    private final EventHandler<KeyEvent> manejadorAtajos = this::manejarAtajosTeclado;

    @FXML
    public void initialize() {
        WebSocketManager.asegurarConexion(ApiClient.getIpServidor());
        iniciarNuevaVenta();
        configurarAtajosTeclado();
        if (tfBuscar != null) {
            tfBuscar.textProperty().addListener((observable, oldValue, newValue) -> {
                mostrarProductosPorCategoria(categoriaActiva);
            });
            tfBuscar.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER && !tarjetasVisibles.isEmpty()) {
                    manejarSeleccionTarjeta(tarjetasVisibles.get(0));
                    tfBuscar.clear();
                    e.consume();
                } else if (e.getCode() == KeyCode.ESCAPE) {
                    tfBuscar.clear();
                    e.consume();
                }
            });
        }
        WebSocketManager.setAccionVentasYStock(() -> {
            System.out.println("Actualizando ventas...");
            new Thread(() -> {
                ConexionSQLite.sincronizarInsumos();
                ConexionSQLite.sincronizarProductos();
                ConexionSQLite.sincronizarDetallesCombo();
                ArrayList<Producto> menuActualizado = ConexionSQLite.obtenerMenuLocal();
                HashMap<String, Insumo> inventarioActualizado = ConexionSQLite.obtenerInventarioLocal();
                ArrayList<Promocion> promosActualizadas = ConexionSQLite.obtenerPromocionesLocal(menuActualizado);
                Platform.runLater(() -> {
                    if (inventarioActualizado != null) {
                        App.attizos.getInventario().getInventarioInsumos().clear();
                        App.attizos.getInventario().getInventarioInsumos().putAll(inventarioActualizado);
                        inventarioFrescoBD = App.attizos.getInventario().getInventarioInsumos();
                    }
                    if (menuActualizado != null && !menuActualizado.isEmpty()) {
                        App.attizos.getMenu().clear();
                        App.attizos.getMenu().addAll(menuActualizado);
                        menuRAM = App.attizos.getMenu();
                    }
                    if (promosActualizadas != null) {
                        App.attizos.setPromocionesActivas(promosActualizadas);
                    }
                    cargarCategorias();
                    mostrarProductosPorCategoria(categoriaActiva);
                    actualizarVistaCarrito();
                    System.out.println("Ventas actualizada.");
                });
            }).start();
        });
    }

    private void iniciarNuevaVenta() {
        tfNombreCli.clear();
        if (tfObservaciones != null) tfObservaciones.clear();
        if (tfBuscar != null) tfBuscar.clear();
        facturaActual = new Factura(0, "");
        detalleSeleccionadoEnCarrito = null;

        inventarioFrescoBD = App.attizos.getInventario().getInventarioInsumos();
        menuRAM = App.attizos.getMenu();
        categoriaActiva = "Todos";
        cargarCategorias();
        mostrarProductosPorCategoria(categoriaActiva);
        actualizarVistaCarrito();
    }

    private void cargarCategorias() {
        Set<String> cats = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (menuRAM != null) {
            for (Producto p : menuRAM) {
                if (p.getEstado() != null && p.getEstado().equals("Activo")
                        && !p.isPromocion() && !p.getCategoria().equalsIgnoreCase("Promocion")) {
                    cats.add(p.getCategoria());
                }
            }
        }
        categoriasDisponibles.clear();
        categoriasDisponibles.add("Todos");
        categoriasDisponibles.add("Promos");
        categoriasDisponibles.addAll(cats);

        if (!categoriasDisponibles.contains(categoriaActiva)) {
            categoriaActiva = "Todos";
        }

        hBCategoria.getChildren().clear();
        botonesCategoria.clear();
        for (String c : categoriasDisponibles) {
            Button btn = crearBotonCategoria(c);
            botonesCategoria.put(c, btn);
            hBCategoria.getChildren().add(btn);
        }
    }

    private Button crearBotonCategoria(String nombreCat) {
        Button btn = new Button(nombreCat.equals("Promos") ? "🔥 Promos" : nombreCat);
        btn.getStyleClass().add(nombreCat.equals(categoriaActiva) ? "menu-button-active" : "menu-button");
        btn.setOnAction(e -> seleccionarCategoria(nombreCat));
        return btn;
    }

    private void seleccionarCategoria(String nombreCat) {
        if (nombreCat.equals(categoriaActiva)) return;

        Button btnAnterior = botonesCategoria.get(categoriaActiva);
        if (btnAnterior != null) {
            btnAnterior.getStyleClass().remove("menu-button-active");
            if (!btnAnterior.getStyleClass().contains("menu-button")) {
                btnAnterior.getStyleClass().add("menu-button");
            }
        }

        categoriaActiva = nombreCat;
        Button btnNuevo = botonesCategoria.get(categoriaActiva);
        if (btnNuevo != null) {
            btnNuevo.getStyleClass().remove("menu-button");
            if (!btnNuevo.getStyleClass().contains("menu-button-active")) {
                btnNuevo.getStyleClass().add("menu-button-active");
            }
        }

        mostrarProductosPorCategoria(categoriaActiva);
        centrarCategoriaActiva();
    }

    private void manejarAtajosTeclado(KeyEvent e) {
        if (!vistaVisible()) return;

        if (e.getCode() == KeyCode.F2 && tfBuscar != null) {
            tfBuscar.requestFocus();
            tfBuscar.selectAll();
            e.consume();
            return;
        }
        if (e.getCode() == KeyCode.F8 && !procesandoVenta) {
            finalizarVenta();
            e.consume();
            return;
        }
        if (e.getCode() == KeyCode.F9 && !procesandoVenta) {
            cobrarConQR(new ActionEvent());
            e.consume();
            return;
        }
        if (e.getCode() == KeyCode.ESCAPE && tfBuscar != null && !tfBuscar.getText().isEmpty()) {
            tfBuscar.clear();
            e.consume();
            return;
        }

        if (e.getCode() != KeyCode.LEFT && e.getCode() != KeyCode.RIGHT) return;
        if (e.isShiftDown() || e.isControlDown() || e.isAltDown() || e.isMetaDown()) return;
        if (e.getTarget() instanceof TextInputControl campo && !campo.getText().isEmpty()) return;

        cambiarCategoria(e.getCode() == KeyCode.RIGHT ? 1 : -1);
        e.consume();
    }

    private void configurarAtajosTeclado() {
        hBCategoria.sceneProperty().addListener((obs, escenaVieja, escenaNueva) -> {
            if (escenaVieja != null) escenaVieja.removeEventFilter(KeyEvent.KEY_PRESSED, manejadorAtajos);
            if (escenaNueva != null) escenaNueva.addEventFilter(KeyEvent.KEY_PRESSED, manejadorAtajos);
        });
    }

    private boolean vistaVisible() {
        if (hBCategoria.getScene() == null) return false;
        for (Node n = hBCategoria; n != null; n = n.getParent()) {
            if (!n.isVisible()) return false;
        }
        return true;
    }

    private void cambiarCategoria(int delta) {
        if (categoriasDisponibles.isEmpty()) return;
        int actual = Math.max(categoriasDisponibles.indexOf(categoriaActiva), 0);
        int nuevo = Math.floorMod(actual + delta, categoriasDisponibles.size());
        seleccionarCategoria(categoriasDisponibles.get(nuevo));
    }

    private void centrarCategoriaActiva() {
        if (sPCategoria == null) return;
        Platform.runLater(() -> {
            int idx = categoriasDisponibles.indexOf(categoriaActiva);
            if (idx < 0 || idx >= hBCategoria.getChildren().size()) return;

            hBCategoria.applyCss();
            hBCategoria.layout();

            double contenido = hBCategoria.getBoundsInLocal().getWidth();
            double vista = sPCategoria.getViewportBounds().getWidth();
            if (contenido <= vista) return;

            Node btn = hBCategoria.getChildren().get(idx);
            double centroBoton = btn.getBoundsInParent().getMinX() + btn.getBoundsInParent().getWidth() / 2;
            double hvalue = (centroBoton - vista / 2) / (contenido - vista);
            sPCategoria.setHvalue(Math.max(0, Math.min(1, hvalue)));
        });
    }

    private void mostrarProductosPorCategoria(String categoria) {
        flPProductos.getChildren().clear();
        tarjetasVisibles.clear();
        String busqueda = (tfBuscar != null && tfBuscar.getText() != null)
                ? tfBuscar.getText().trim().toLowerCase()
                : "";

        if (categoria.equalsIgnoreCase("Promos") || categoria.equalsIgnoreCase("Todos")) {
            ArrayList<Promocion> listaPromos = App.attizos.getPromocionesActivas();
            if (listaPromos != null) {
                for (Promocion promo : listaPromos) {
                    if (esPromocionValidaHoy(promo)) {
                        if (promo.getNombre().toLowerCase().contains(busqueda)) {
                            crearTarjetaPromocion(promo);
                        }
                    }
                }
            }
        }

        if (menuRAM != null && !categoria.equalsIgnoreCase("Promos")) {
            Map<String, List<Producto>> grupos = new LinkedHashMap<>();

            for (Producto p : App.attizos.getMenu()) {
                if (p.getEstado() != null && p.getEstado().equals("Activo")
                        && !p.isPromocion() && !p.getCategoria().equalsIgnoreCase("Promocion")) {
                    boolean coincideCategoria = categoria.equalsIgnoreCase("Todos")
                            || p.getCategoria().equalsIgnoreCase(categoria);
                    if (!coincideCategoria) continue;

                    String clave = claveGrupoProducto(p);
                    grupos.computeIfAbsent(clave, k -> new ArrayList<>()).add(p);
                }
            }

            for (List<Producto> variantes : grupos.values()) {
                boolean coincideBusqueda = busqueda.isEmpty() || variantes.stream().anyMatch(v ->
                        v.getNombre().toLowerCase().contains(busqueda)
                                || v.getTamano().toLowerCase().contains(busqueda));
                if (!coincideBusqueda) continue;

                variantes.sort(Comparator
                        .comparingInt((Producto v) -> ordenTamano(v.getTamano()))
                        .thenComparingDouble(Producto::getPrecio));

                crearTarjetaProductoAgrupado(variantes);
            }
        }

        actualizarTarjetasEnVivo();
    }

    private String claveGrupoProducto(Producto p) {
        return normalizarTexto(p.getCategoria()) + "|" + normalizarTexto(p.getNombre());
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("\\s+", " ");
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

    private boolean tieneVariantesDeTamano(List<Producto> variantes) {
        if (variantes == null || variantes.isEmpty()) return false;
        if (variantes.size() > 1) return true;
        String t = variantes.get(0).getTamano();
        return t != null && !t.trim().isEmpty();
    }

    private ModalSeleccionProducto.EstadoStockVivo obtenerEstadoStockActual(List<Producto> variantesProducto) {
        Map<Integer, Integer> prodReservados = new HashMap<>();
        Map<String, Double> insumosReservados = new HashMap<>();
        acumularConsumoCarrito(prodReservados, insumosReservados, null, false);

        Set<Integer> idsVariantes = new HashSet<>();
        if (variantesProducto != null) {
            for (Producto v : variantesProducto) {
                idsVariantes.add(v.getId());
            }
        }

        Map<Integer, Integer> enCarritoPorId = new HashMap<>();
        List<DetalleFactura> lineasProducto = new ArrayList<>();
        for (DetalleFactura df : facturaActual.getDetalles()) {
            int idProd = df.getProducto().getId();
            enCarritoPorId.merge(idProd, df.getCantidad(), Integer::sum);
            if (idsVariantes.contains(idProd)) {
                lineasProducto.add(df);
            }
        }
        return new ModalSeleccionProducto.EstadoStockVivo(prodReservados, insumosReservados, enCarritoPorId, lineasProducto);
    }

    private void manejarSeleccionTarjeta(TarjetaCatalogoRef ref) {
        if (procesandoVenta || ref == null) return;

        if (ref.esPromocion) {
            agregarAlCarrito(ref.variantes.get(0), null);
            return;
        }

        if (!tieneVariantesDeTamano(ref.variantes)) {
            agregarAlCarrito(ref.variantes.get(0), null);
            return;
        }

        boolean hayAlgunoDisponible = ref.variantes.stream().anyMatch(v -> calcularDisponibilidadEnVivo(v) > 0);
        boolean hayEnCarrito = facturaActual.getDetalles().stream()
                .anyMatch(df -> ref.variantes.stream().anyMatch(v -> v.getId() == df.getProducto().getId()));

        if (!hayAlgunoDisponible && !hayEnCarrito) {
            String motivo = obtenerMotivoSinStock(ref.variantes.get(0), null);
            mostrarAlerta("Sin Stock", "No hay tamaños disponibles para: " + ref.nombreVisible + ".\n👉 " + motivo, Alert.AlertType.WARNING);
            return;
        }

        Window owner = flPProductos.getScene() != null ? flPProductos.getScene().getWindow() : null;
        HashMap<String, Insumo> inventarioActual = App.attizos.getInventario().getInventarioInsumos();

        ModalSeleccionProducto.AccionesCarritoModal accionesModal = new ModalSeleccionProducto.AccionesCarritoModal() {
            @Override
            public void incrementar(DetalleFactura detalle) {
                incrementarDetalleDirecto(detalle);
            }

            @Override
            public void reducir(DetalleFactura detalle) {
                reducirDetalleDirecto(detalle);
            }

            @Override
            public void quitar(DetalleFactura detalle) {
                quitarDetalleDirecto(detalle);
            }
        };

        ModalSeleccionProducto.mostrarSelectorTamanosYExtrasEnVivo(
                owner,
                ref.nombreVisible,
                ref.variantes,
                () -> obtenerEstadoStockActual(ref.variantes),
                this::agregarAlCarrito,
                accionesModal,
                inventarioActual
        );
    }

    private void abrirExtrasParaLineaCarrito(DetalleFactura df) {
        if (procesandoVenta || df == null || df.getProducto() == null) return;

        Map<Integer, Integer> prodReservados = new HashMap<>();
        Map<String, Double> insumosSinExtrasDeEstaLinea = new HashMap<>();
        acumularConsumoCarrito(prodReservados, insumosSinExtrasDeEstaLinea, df, true);

        Window owner = vBoxCarrito.getScene() != null ? vBoxCarrito.getScene().getWindow() : null;
        HashMap<String, Insumo> inventarioActual = App.attizos.getInventario().getInventarioInsumos();

        Optional<ModalSeleccionProducto.ResultadoSeleccion> resultado =
                (df.getProducto().isPromocion() && df.getProducto() instanceof Promocion promo)
                        ? ModalSeleccionProducto.mostrarSelectorExtrasPromocionCarrito(
                                owner,
                                promo,
                                df.getExtras(),
                                df.getCantidad(),
                                prodReservados,
                                insumosSinExtrasDeEstaLinea,
                                inventarioActual)
                        : ModalSeleccionProducto.mostrarSelectorSoloExtras(
                                owner,
                                df.getProducto(),
                                df.getExtras(),
                                df.getCantidad(),
                                prodReservados,
                                insumosSinExtrasDeEstaLinea,
                                inventarioActual);

        resultado.ifPresent(res -> {
            if (res.isAplicarSoloAUnaUnidad() && df.getCantidad() > 1) {
                facturaActual.modificarCantidadDetalle(df, df.getCantidad() - 1);
                DetalleFactura nuevo = facturaActual.agregarProductoConExtras(df.getProducto(), 1, res.getExtras());
                detalleSeleccionadoEnCarrito = nuevo;
            } else {
                df.setExtras(res.getExtras());
                fusionarLineasIdenticasSiExisten(df);
                facturaActual.recalcularTotal();
            }
            actualizarVistaCarrito();
            actualizarTarjetasEnVivo();
        });
    }

    private void fusionarLineasIdenticasSiExisten(DetalleFactura modificado) {
        for (DetalleFactura otro : new ArrayList<>(facturaActual.getDetalles())) {
            if (otro != modificado && otro.mismaConfiguracion(modificado.getProducto(), modificado.getExtras())) {
                otro.setCantidad(otro.getCantidad() + modificado.getCantidad());
                facturaActual.eliminarDetalle(modificado);
                if (detalleSeleccionadoEnCarrito == modificado) {
                    detalleSeleccionadoEnCarrito = otro;
                }
                return;
            }
        }
    }

    private boolean agregarAlCarrito(Producto p, List<ExtraSeleccionado> extras) {
        if (procesandoVenta || p == null) return false;

        String motivoFalta = verificarStockParaAgregarUnaUnidad(p, extras);
        if (motivoFalta != null) {
            mostrarAlerta("Sin Stock", "No se puede agregar: " + p.getNombreConTamano() + ".\n👉 " + motivoFalta, Alert.AlertType.WARNING);
            return false;
        }

        facturaActual.agregarProductoConExtras(p, 1, extras);
        actualizarVistaCarrito();
        actualizarTarjetasEnVivo();
        return true;
    }

    private String verificarStockParaAgregarUnaUnidad(Producto p, List<ExtraSeleccionado> extras) {
        Map<Integer, Integer> prodReservados = new HashMap<>();
        Map<String, Double> insumosReservados = new HashMap<>();
        acumularConsumoCarrito(prodReservados, insumosReservados, null, false);

        Map<Integer, Integer> prodIncremento = new HashMap<>();
        Map<String, Double> insumosIncremento = new HashMap<>();
        registrarConsumoProducto(p, 1, prodIncremento, insumosIncremento);

        if (extras != null) {
            for (ExtraSeleccionado ex : extras) {
                if (ex != null && ex.getCantidadExtra() > 0) {
                    insumosIncremento.merge(ex.getCodigoInsumo(), ex.getConsumoInsumoPorUnidad(), Double::sum);
                }
            }
        }

        for (Map.Entry<Integer, Integer> entry : prodIncremento.entrySet()) {
            int idProd = entry.getKey();
            int cantReq = entry.getValue();
            Producto objetivo = buscarProductoPorId(idProd, p);
            int reservado = prodReservados.getOrDefault(idProd, 0);
            double libre = (objetivo != null ? objetivo.getStock() : 0) - reservado;
            if (libre < cantReq) {
                String nom = objetivo != null ? objetivo.getNombreConTamano() : ("ID " + idProd);
                return "Producto físico agotado: " + nom + "\n(Disponibles: " + (int) Math.max(libre, 0) + ")";
            }
        }

        HashMap<String, Insumo> inv = App.attizos.getInventario().getInventarioInsumos();
        for (Map.Entry<String, Double> entry : insumosIncremento.entrySet()) {
            String cod = entry.getKey();
            double cantNec = entry.getValue();
            Insumo ins = inv.get(cod);
            if (ins == null || ins.isVencido()) {
                return "El insumo está vencido o eliminado: " + (ins != null ? ins.getNombre() : cod);
            }
            double libre = ins.getStockActual() - insumosReservados.getOrDefault(cod, 0.0);
            if (libre + 0.0001 < cantNec) {
                return "Falta insumo: " + ins.getNombre() + "\n(Solo quedan " + String.format("%.2f", Math.max(libre, 0)) + " " + ins.getUnidad() + " libres)";
            }
        }

        return null;
    }

    private Producto buscarProductoPorId(int id, Producto respaldo) {
        if (respaldo != null && respaldo.getId() == id) return respaldo;
        if (App.attizos.getMenu() != null) {
            for (Producto prod : App.attizos.getMenu()) {
                if (prod.getId() == id) return prod;
            }
        }
        return respaldo;
    }

    private String obtenerMotivoSinStock(Producto p, List<ExtraSeleccionado> extras) {
        String motivo = verificarStockParaAgregarUnaUnidad(p, extras);
        return motivo != null ? motivo : "Stock insuficiente.";
    }

    @FXML
    void reducirProducto() {
        if (procesandoVenta) return;
        if (detalleSeleccionadoEnCarrito == null) {
            mostrarAlerta("Atención", "Seleccione un producto del carrito para reducir su cantidad.", Alert.AlertType.WARNING);
            return;
        }
        reducirDetalleDirecto(detalleSeleccionadoEnCarrito);
    }

    @FXML
    void quitarProducto() {
        if (procesandoVenta) return;
        if (detalleSeleccionadoEnCarrito == null) {
            mostrarAlerta("Atención", "Seleccione un producto del carrito para eliminarlo.", Alert.AlertType.WARNING);
            return;
        }
        quitarDetalleDirecto(detalleSeleccionadoEnCarrito);
    }

    @FXML
    void cobrarConQR(ActionEvent event) {
        if (procesandoVenta) return;
        if (facturaActual.getTotal() <= 0) {
            mostrarAlerta("Carrito Vacío", "⚠ Agregue productos antes de cobrar.", Alert.AlertType.WARNING);
            return;
        }
        if (ConfigurationApp.isQrManual()) {
            boolean confirmado = AlertaPersonalizada.mostrarConfirmacion(
                    "Cobro con QR",
                    String.format("Total: Bs. %.2f\n\n¿Confirmas que el pago por QR llegó al celular?", facturaActual.getTotal())
            );
            if (confirmado) {
                procesarVentaFinal("QR");
            }
            return;
        }

        if (!ApiClient.isServidorDisponible()) {
            mostrarAlerta("Servidor No Disponible", "El cobro por QR requiere conexión con el servidor central.", Alert.AlertType.WARNING);
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/ModalCobroQR.fxml"));
            Parent root = loader.load();

            CobroQRController controller = loader.getController();
            controller.inicializarCobro(facturaActual.getTotal(), tfNombreCli.getText());

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.initStyle(StageStyle.TRANSPARENT);
            stage.setOnHidden(e -> controller.limpiarAlCerrar());

            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);
            stage.setScene(scene);

            stage.showAndWait();

            if (controller.isPagoCompletado()) {
                procesarVentaFinal("QR");
            } else {
                mostrarAlerta("Operación Cancelada", "El cobro QR fue cancelado. ", Alert.AlertType.WARNING);
            }
        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Error", "No se pudo mostrar el QR por el momento.", Alert.AlertType.ERROR);
        }
    }

    @FXML
    void finalizarVenta() {
        if (procesandoVenta) return;
        if (facturaActual.getTotal() <= 0) {
            mostrarAlerta("Carrito Vacío", "⚠ Agregue productos antes de cobrar.", Alert.AlertType.WARNING);
            return;
        }
        if (mostrarModalPagoEfectivo(facturaActual.getTotal())) {
            procesarVentaFinal("Efectivo");
        }
    }

    private boolean mostrarModalPagoEfectivo(double total) {
        final boolean[] confirmado = {false};
        Stage modal = new Stage();
        modal.initModality(Modality.APPLICATION_MODAL);
        modal.initStyle(StageStyle.UTILITY);
        modal.setTitle("Cobro en Efectivo");
        modal.setResizable(false);

        VBox root = new VBox(12);
        root.setPadding(new Insets(18));
        root.setPrefWidth(360);
        root.setStyle("-fx-background-color: #FFFFFF;");

        Label lblTot = new Label("Total a Cobrar: Bs. " + String.format("%.2f", total));
        lblTot.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #111111;");

        TextField txtRecibido = new TextField(String.format(Locale.US, "%.2f", total));
        txtRecibido.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label lblVuelto = new Label("Vuelto: Bs. 0.00");
        lblVuelto.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");

        Button btnConfirmar = new Button("✅ Confirmar Cobro (Enter)");
        btnConfirmar.setMaxWidth(Double.MAX_VALUE);
        btnConfirmar.setStyle("-fx-background-color: #218c4e; -fx-text-fill: #FFFFFF; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 10; -fx-background-radius: 8; -fx-cursor: hand;");

        Runnable actualizarVuelto = () -> {
            try {
                double recibido = Double.parseDouble(txtRecibido.getText().trim().replace(",", "."));
                double vuelto = recibido - total;
                if (vuelto < -0.009) {
                    lblVuelto.setText("Falta: Bs. " + String.format("%.2f", Math.abs(vuelto)));
                    lblVuelto.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #D32F2F;");
                    btnConfirmar.setDisable(true);
                } else {
                    lblVuelto.setText("Vuelto: Bs. " + String.format("%.2f", Math.max(vuelto, 0.0)));
                    lblVuelto.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");
                    btnConfirmar.setDisable(false);
                }
            } catch (NumberFormatException ex) {
                lblVuelto.setText("Ingrese un monto válido");
                lblVuelto.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #D32F2F;");
                btnConfirmar.setDisable(true);
            }
        };
        txtRecibido.textProperty().addListener((o, a, b) -> actualizarVuelto.run());

        FlowPane billetes = new FlowPane(6, 6);
        Button btnExacto = new Button("Exacto");
        btnExacto.setStyle("-fx-background-color: #E8F5E9; -fx-text-fill: #1B5E20; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;");
        btnExacto.setOnAction(e -> {
            txtRecibido.setText(String.format(Locale.US, "%.2f", total));
            txtRecibido.requestFocus();
            txtRecibido.selectAll();
        });
        billetes.getChildren().add(btnExacto);

        for (int corte : new int[]{10, 20, 50, 100, 200}) {
            if (corte > total) {
                Button b = new Button("Bs. " + corte);
                b.setStyle("-fx-background-color: #F3F4F6; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;");
                b.setOnAction(e -> {
                    txtRecibido.setText(String.format(Locale.US, "%.2f", (double) corte));
                    txtRecibido.requestFocus();
                    txtRecibido.selectAll();
                });
                billetes.getChildren().add(b);
            }
        }

        Runnable confirmar = () -> {
            if (!btnConfirmar.isDisabled()) {
                confirmado[0] = true;
                modal.close();
            }
        };
        btnConfirmar.setOnAction(e -> confirmar.run());
        txtRecibido.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) { confirmar.run(); e.consume(); }
            else if (e.getCode() == KeyCode.ESCAPE) { modal.close(); e.consume(); }
        });

        root.getChildren().addAll(lblTot, new Label("Monto recibido (Bs):"), txtRecibido, billetes, lblVuelto, btnConfirmar);
        modal.setScene(new Scene(root));
        Platform.runLater(() -> { txtRecibido.requestFocus(); txtRecibido.selectAll(); });
        modal.showAndWait();
        return confirmado[0];
    }

    private void procesarVentaFinal(String metodoPago) {
        if (procesandoVenta) return;

        String nombreCli = tfNombreCli.getText().trim();
        if (nombreCli.isEmpty()) nombreCli = "Sin Nombre";

        String observacionesFinal = (tfObservaciones != null && tfObservaciones.getText() != null)
                ? tfObservaciones.getText().trim()
                : "";

        if (facturaActual.getTotal() <= 0) {
            mostrarAlerta("Carrito Vacío", "⚠ Agregue productos antes de cobrar.", Alert.AlertType.WARNING);
            return;
        }

        procesandoVenta = true;
        final String clienteFinal = nombreCli;
        final boolean usarCocina = ConfigurationApp.isTieneCocina();
        final boolean usarImpresora = ConfigurationApp.isImpresionActivada();
        final boolean requierePrep = facturaActual.requierePreparacion();
        final boolean enviarPantallaCocina = requierePrep && usarCocina;
        final String estadoVenta = enviarPantallaCocina ? "En cocina" : "Finalizada";

        facturaActual.setEstado(estadoVenta);
        facturaActual.setNombreCliente(clienteFinal);
        facturaActual.setObservaciones(observacionesFinal);

        final Factura facturaSnapshot = facturaActual;
        final double totalSnapshot = facturaActual.getTotal();
        final List<DetalleFactura> detallesSnapshot = new ArrayList<>(facturaSnapshot.getDetalles());
        final String jsonVenta;

        try {
            List<Object> detallesOffline = new ArrayList<>();
            for (DetalleFactura df : detallesSnapshot) {
                Map<String, Object> detMap = new HashMap<>();
                detMap.put("id_producto", df.getProducto().getId());
                detMap.put("cantidad", df.getCantidad());
                detMap.put("precio", df.getProducto().getPrecio());
                detMap.put("tieneReceta", df.getProducto().tieneReceta());

                if (df.tieneExtras()) {
                    List<Map<String, Object>> extrasOffline = new ArrayList<>();
                    for (ExtraSeleccionado ex : df.getExtras()) {
                        Map<String, Object> exMap = new HashMap<>();
                        exMap.put("codigoInsumo", ex.getCodigoInsumo());
                        exMap.put("nombreInsumo", ex.getNombreInsumo());
                        exMap.put("cantidadExtra", ex.getCantidadExtra());
                        exMap.put("cantidadInsumo", ex.getCantidadInsumo());
                        exMap.put("precioUnitario", ex.getPrecioUnitario());
                        extrasOffline.add(exMap);
                    }
                    detMap.put("extras", extrasOffline);
                }
                detallesOffline.add(detMap);
            }
            Map<String, Object> ventaOfflineMap = new HashMap<>();
            ventaOfflineMap.put("cliente", clienteFinal);
            ventaOfflineMap.put("total", totalSnapshot);
            ventaOfflineMap.put("metodo_pago", metodoPago);
            ventaOfflineMap.put("estado", estadoVenta);
            ventaOfflineMap.put("observaciones", observacionesFinal);
            ventaOfflineMap.put("detalles", detallesOffline);
            jsonVenta = jsonMapper.writeValueAsString(ventaOfflineMap);
        } catch (Exception e) {
            procesandoVenta = false;
            mostrarAlerta("Error", "No se pudo preparar la venta: " + e.getMessage(), Alert.AlertType.ERROR);
            return;
        }

        lblTotal.setText("⏳...");

        new Thread(() -> {
            try {
                int numeroTicketDiario = -1;
                int numeroFacturaGlobal = -1;

                if (ApiClient.isServidorDisponible()) {
                    App.modoOffline = false;
                    int[] resultados = ApiClient.registrarVenta(clienteFinal, totalSnapshot, detallesSnapshot, estadoVenta, metodoPago, observacionesFinal);
                    if (resultados != null) {
                        numeroFacturaGlobal = resultados[0];
                        numeroTicketDiario = resultados[1];
                        ConexionSQLite.actualizarSecuenciaLocal(numeroTicketDiario);
                    }
                } else {
                    App.modoOffline = true;
                }

                if (numeroTicketDiario <= 0) {
                    numeroTicketDiario = ConexionSQLite.obtenerSiguienteTicketOffline();
                    numeroFacturaGlobal = 0;
                    boolean guardadoOffline = ConexionSQLite.guardarVentaOffline(jsonVenta);
                    if (!guardadoOffline) {
                        Platform.runLater(() -> {
                            lblTotal.setText(String.format("%.2f", totalSnapshot));
                            mostrarAlerta("Error Crítico", "No se pudo registrar la venta localmente.", Alert.AlertType.ERROR);
                            procesandoVenta = false;
                        });
                        return;
                    }
                }

                final int ticketFinal = numeroTicketDiario;
                final int facturaIdFinal = numeroFacturaGlobal;

                Platform.runLater(() -> {
                    facturaSnapshot.setNumeroFactura(facturaIdFinal);
                    facturaSnapshot.setNumeroTicket(ticketFinal);

                    for (DetalleFactura df : detallesSnapshot) {
                        Producto p = df.getProducto();
                        int cantVendida = df.getCantidad();
                        if (p.isPromocion()) {
                            Promocion promo = (Promocion) p;
                            for (DetalleCombo itemCombo : promo.getProductosCombo()) {
                                descontarStockProductoFisico(itemCombo.getProducto(), itemCombo.getCantidad() * cantVendida);
                            }
                        } else {
                            descontarStockProductoFisico(p, cantVendida);
                        }

                        if (df.tieneExtras()) {
                            HashMap<String, Insumo> inv = App.attizos.getInventario().getInventarioInsumos();
                            for (ExtraSeleccionado ex : df.getExtras()) {
                                Insumo ins = inv.get(ex.getCodigoInsumo());
                                if (ins != null) {
                                    double consumo = ex.getConsumoInsumoPorUnidad() * cantVendida;
                                    ins.setStockActual(Math.max(0.0, ins.getStockActual() - consumo));
                                }
                            }
                        }
                    }

                    iniciarNuevaVenta();
                    procesandoVenta = false;

                    if (usarImpresora) {
                        gestionarImpresionAsincrona(facturaSnapshot, ticketFinal, metodoPago, requierePrep);
                    }
                });

                if (!App.modoOffline) {
                    ConexionSQLite.subirVentasPendientes();
                    ConexionSQLite.sincronizarInsumos();
                    ConexionSQLite.sincronizarProductos();
                }
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    lblTotal.setText(String.format("%.2f", totalSnapshot));
                    mostrarAlerta("Error", "Ocurrió un error al procesar la venta: " + e.getMessage(), Alert.AlertType.ERROR);
                    procesandoVenta = false;
                });
            }
        }).start();
    }

    private void gestionarImpresionAsincrona(Factura factura, int ticketDiario, String metodoPago, boolean requierePrep) {
        int anchoPapel = ImpresoraTermica.ANCHO_80MM;
        String impresoraConfig = null;

        boolean impCliente = ConfigurationApp.isImprimirTicketCliente();
        boolean impCocina = ConfigurationApp.isImprimirTicketCocina() && requierePrep;

        if (!impCliente && !impCocina) {
            return;
        }

        if (impCliente && impCocina) {
            new Thread(() -> {
                boolean okDoble = ImpresoraTermica.imprimirTicketDoble(factura, ticketDiario, metodoPago, impresoraConfig, anchoPapel);
                Platform.runLater(() -> {
                    if (okDoble) {
                        mostrarAlerta("¡Venta registrada!", "Cobro exitoso (" + metodoPago + ").\nTickets de cliente y cocina impresos.", Alert.AlertType.INFORMATION);
                    } else {
                        mostrarAlerta("Aviso de Impresión", "La venta se registró (Turno #" + String.format("%03d", ticketDiario) + "), pero no se detectó la impresora térmica.", Alert.AlertType.WARNING);
                    }
                });
            }).start();
        } else if (!impCliente && impCocina) {
            new Thread(() -> {
                boolean okCocina = ImpresoraTermica.imprimirTicketCocina(factura, ticketDiario, metodoPago, impresoraConfig, anchoPapel);
                Platform.runLater(() -> {
                    if (okCocina) {
                        mostrarAlerta("¡Venta registrada!", "Cobro exitoso (" + metodoPago + ").\nComanda de cocina impresa.", Alert.AlertType.INFORMATION);
                    } else {
                        mostrarAlerta("Aviso de Impresión", "La venta se registró (Turno #" + String.format("%03d", ticketDiario) + "), pero no se detectó la impresora térmica.", Alert.AlertType.WARNING);
                    }
                });
            }).start();
        } else {
            // Solo ticket de cliente activo
            if (requierePrep) {
                new Thread(() -> {
                    boolean okCli = ImpresoraTermica.imprimirTicketCliente(factura, ticketDiario, metodoPago, impresoraConfig, anchoPapel);
                    Platform.runLater(() -> {
                        if (okCli) {
                            mostrarAlerta("¡Venta registrada!", "Cobro exitoso (" + metodoPago + ").\nTicket de cliente impreso.", Alert.AlertType.INFORMATION);
                        } else {
                            mostrarAlerta("Aviso de Impresión", "La venta se registró (Turno #" + String.format("%03d", ticketDiario) + "), pero no se detectó la impresora térmica.", Alert.AlertType.WARNING);
                        }
                    });
                }).start();
            } else {
                boolean imprimir = AlertaPersonalizada.mostrarConfirmacion(
                        "Ahorro de Papel",
                        "Venta registrada con éxito (" + metodoPago + ").\n\n¿El cliente solicita su comprobante impreso?"
                );
                if (imprimir) {
                    new Thread(() -> {
                        boolean okCli = ImpresoraTermica.imprimirTicketCliente(factura, ticketDiario, metodoPago, impresoraConfig, anchoPapel);
                        if (!okCli) {
                            Platform.runLater(() -> mostrarAlerta("Error de Impresión", "No se pudo imprimir el comprobante. Verifique la impresora predeterminada.", Alert.AlertType.WARNING));
                        }
                    }).start();
                }
            }
        }
    }

    private void mostrarAlerta(String titulo, String mensaje, Alert.AlertType tipo) {
        AlertaPersonalizada.mostrarAlerta(titulo, mensaje, tipo);
    }

    private void crearTarjetaPromocion(Promocion promo) {
        VBox card = new VBox(8);
        card.getStyleClass().add("sale-product-card");
        card.setStyle("-fx-border-color: #FF4B2B; -fx-border-width: 2; -fx-border-radius: 10; -fx-effect: dropshadow(gaussian, rgba(255, 75, 43, 0.4), 10, 0, 0, 2);");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(140);
        card.setMaxWidth(140);
        card.setMinHeight(Region.USE_PREF_SIZE);

        Label lblBadge = crearBadgeCarrito();

        ImageView imgView = new ImageView(UtilidadesImagen.obtenerImagenOptimizada(promo.getImagenURL()));
        imgView.setFitHeight(80);
        imgView.setFitWidth(80);
        imgView.setPreserveRatio(true);
        imgView.getStyleClass().add("product-image-view");

        StackPane imgContainer = new StackPane(imgView, lblBadge);
        StackPane.setAlignment(lblBadge, Pos.TOP_RIGHT);

        Label lblTag = new Label("✨ PROMO");
        lblTag.setStyle("-fx-background-color: linear-gradient(to right, #ff416c, #ff4b2b); -fx-text-fill: white; -fx-padding: 2 6; -fx-background-radius: 5; -fx-font-size: 11px; -fx-font-weight: bold;");

        Label name = new Label(promo.getNombre());
        name.getStyleClass().add("product-name");
        name.setStyle("-fx-text-fill: #FF4B2B; -fx-font-weight: bold;");
        name.setWrapText(true);
        name.setTextAlignment(TextAlignment.CENTER);
        name.setMaxWidth(130);
        name.setMinHeight(Region.USE_PREF_SIZE);

        Label price = new Label("Bs. " + String.format("%.2f", promo.getPrecio()));
        price.getStyleClass().add("product-price");

        Label lblStock = new Label();
        card.getChildren().addAll(lblTag, imgContainer, name, price, lblStock);

        TarjetaCatalogoRef ref = new TarjetaCatalogoRef(promo.getNombre(), Collections.singletonList(promo), true, card, lblStock, lblBadge);
        card.setOnMouseClicked(e -> manejarSeleccionTarjeta(ref));
        flPProductos.getChildren().add(card);
        tarjetasVisibles.add(ref);
    }

    private void crearTarjetaProductoAgrupado(List<Producto> variantes) {
        Producto principal = variantes.get(0);
        String imgUrl = variantes.stream()
                .map(Producto::getImagenURL)
                .filter(u -> u != null && !u.trim().isEmpty() && !u.endsWith("default.png"))
                .findFirst()
                .orElse(principal.getImagenURL());

        double precioMin = variantes.stream().mapToDouble(Producto::getPrecio).min().orElse(principal.getPrecio());
        double precioMax = variantes.stream().mapToDouble(Producto::getPrecio).max().orElse(principal.getPrecio());
        String textoPrecio = (variantes.size() > 1 && Math.abs(precioMax - precioMin) > 0.001)
                ? "Desde Bs. " + String.format("%.2f", precioMin)
                : "Bs. " + String.format("%.2f", precioMin);

        VBox card = new VBox(8);
        card.getStyleClass().add("sale-product-card");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(140);
        card.setMaxWidth(140);
        card.setMinHeight(Region.USE_PREF_SIZE);

        Label lblBadge = crearBadgeCarrito();

        ImageView imgView = new ImageView(UtilidadesImagen.obtenerImagenOptimizada(imgUrl));
        imgView.setFitHeight(80);
        imgView.setFitWidth(80);
        imgView.setPreserveRatio(true);
        imgView.getStyleClass().add("product-image-view");

        StackPane imgContainer = new StackPane(imgView, lblBadge);
        StackPane.setAlignment(lblBadge, Pos.TOP_RIGHT);

        Label name = new Label(principal.getNombre());
        name.getStyleClass().add("product-name");
        name.setWrapText(true);
        name.setTextAlignment(TextAlignment.CENTER);
        name.setMaxWidth(130);
        name.setMinHeight(Region.USE_PREF_SIZE);

        Label price = new Label(textoPrecio);
        price.getStyleClass().add("product-price");
        if (textoPrecio.startsWith("Desde")) {
            price.setStyle("-fx-font-size: 16px;");
        }

        Label lblStock = new Label();
        card.getChildren().addAll(imgContainer, name, price, lblStock);

        TarjetaCatalogoRef ref = new TarjetaCatalogoRef(principal.getNombre(), variantes, false, card, lblStock, lblBadge);
        card.setOnMouseClicked(e -> manejarSeleccionTarjeta(ref));
        flPProductos.getChildren().add(card);
        tarjetasVisibles.add(ref);
    }

    private Label crearBadgeCarrito() {
        Label lblBadge = new Label();
        lblBadge.setStyle("-fx-background-color: #111111; -fx-text-fill: #FFFFFF; -fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-padding: 1 7;");
        lblBadge.setVisible(false);
        lblBadge.setManaged(false);
        return lblBadge;
    }

    private void actualizarTarjetasEnVivo() {
        Map<Integer, Integer> enCarritoPorId = new HashMap<>();
        for (DetalleFactura df : facturaActual.getDetalles()) {
            enCarritoPorId.merge(df.getProducto().getId(), df.getCantidad(), Integer::sum);
        }

        for (TarjetaCatalogoRef ref : tarjetasVisibles) {
            int maxStock = 0;
            int totalEnCarrito = 0;
            for (Producto v : ref.variantes) {
                int s = calcularDisponibilidadEnVivo(v);
                if (s > maxStock) maxStock = s;
                totalEnCarrito += enCarritoPorId.getOrDefault(v.getId(), 0);
            }

            if (maxStock > 0) {
                ref.lblStock.setText(ref.variantes.size() > 1 ? "Disponible" : ("Stock: " + maxStock));
                ref.lblStock.setStyle("-fx-text-fill: #218c4e; -fx-font-weight: bold;");
                ref.card.setOpacity(1.0);
            } else {
                ref.lblStock.setText("AGOTADO");
                ref.lblStock.setStyle("-fx-text-fill: #ff4c4c; -fx-font-weight: bold;");
                ref.card.setOpacity(0.48);
            }

            ref.lblBadgeCarrito.setVisible(totalEnCarrito > 0);
            ref.lblBadgeCarrito.setManaged(totalEnCarrito > 0);
            if (totalEnCarrito > 0) ref.lblBadgeCarrito.setText(String.valueOf(totalEnCarrito));
        }
    }

    private void incrementarDetalleDirecto(DetalleFactura df) {
        if (procesandoVenta || df == null) return;
        String motivo = verificarStockParaAgregarUnaUnidad(df.getProducto(), df.getExtras());
        if (motivo != null) {
            mostrarAlerta("Sin Stock", "No se puede agregar otra unidad de: " + df.getProducto().getNombreConTamano() + ".\n👉 " + motivo, Alert.AlertType.WARNING);
            return;
        }
        facturaActual.modificarCantidadDetalle(df, df.getCantidad() + 1);
        actualizarVistaCarrito();
        actualizarTarjetasEnVivo();
    }

    private void reducirDetalleDirecto(DetalleFactura df) {
        if (procesandoVenta || df == null) return;
        int nuevaCant = df.getCantidad() - 1;
        if (nuevaCant > 0) {
            facturaActual.modificarCantidadDetalle(df, nuevaCant);
        } else {
            facturaActual.eliminarDetalle(df);
            if (detalleSeleccionadoEnCarrito == df) {
                detalleSeleccionadoEnCarrito = null;
            }
        }
        actualizarVistaCarrito();
        actualizarTarjetasEnVivo();
    }

    private void quitarDetalleDirecto(DetalleFactura df) {
        if (procesandoVenta || df == null) return;
        facturaActual.eliminarDetalle(df);
        if (detalleSeleccionadoEnCarrito == df) {
            detalleSeleccionadoEnCarrito = null;
        }
        actualizarVistaCarrito();
        actualizarTarjetasEnVivo();
    }

    private void actualizarVistaCarrito() {
        vBoxCarrito.getChildren().clear();

        double imgSize = 42.0;
        String estiloMini = "-fx-font-size: 12px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 2 8; -fx-cursor: hand;";

        for (DetalleFactura df : facturaActual.getDetalles()) {
            Producto p = df.getProducto();

            VBox itemContainer = new VBox(5);
            itemContainer.getStyleClass().add("cart-item");
            if (detalleSeleccionadoEnCarrito == df) {
                itemContainer.getStyleClass().add("cart-item-selected");
            }

            HBox topRow = new HBox(10);
            topRow.setAlignment(Pos.CENTER_LEFT);

            ImageView imgView = new ImageView(UtilidadesImagen.obtenerImagenOptimizada(p.getImagenURL()));
            imgView.setFitHeight(imgSize);
            imgView.setFitWidth(imgSize);
            imgView.setPreserveRatio(false);
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(imgSize, imgSize);
            clip.setArcWidth(10);
            clip.setArcHeight(10);
            imgView.setClip(clip);

            VBox textos = new VBox(2);
            textos.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(p.getNombreConTamano());
            name.getStyleClass().add("cart-product-name");
            name.setMaxWidth(135);
            name.setWrapText(true);

            Label unitPrice = new Label("Bs. " + String.format("%.2f", df.getPrecioUnitarioConExtras()) + " c/u");
            unitPrice.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
            textos.getChildren().addAll(name, unitPrice);

            if (df.tieneExtras()) {
                for (ExtraSeleccionado ex : df.getExtras()) {
                    String cantEx = ex.getCantidadExtra() > 1 ? (ex.getCantidadExtra() + "x ") : "";
                    Label lblEx = new Label("+ " + cantEx + ex.getNombreInsumo() + " (+Bs. " + String.format("%.2f", ex.getSubtotalPorUnidad()) + ")");
                    lblEx.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #8A6400; -fx-font-weight: bold;");
                    lblEx.setMaxWidth(145);
                    lblEx.setWrapText(true);
                    textos.getChildren().add(lblEx);
                }
            }

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label price = new Label("Bs. " + String.format("%.2f", df.getSubtotal()));
            price.getStyleClass().add("cart-product-price");

            topRow.getChildren().addAll(imgView, textos, spacer, price);

            HBox controlsRow = new HBox(6);
            controlsRow.setAlignment(Pos.CENTER_LEFT);

            Button btnMenos = new Button("-");
            btnMenos.setStyle(estiloMini + "-fx-background-color: #F3F4F6; -fx-text-fill: #111111;");
            btnMenos.setOnAction(e -> { e.consume(); reducirDetalleDirecto(df); });

            Label qty = new Label("x" + df.getCantidad());
            qty.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #111111; -fx-padding: 0 4;");

            Button btnMas = new Button("+");
            btnMas.setStyle(estiloMini + "-fx-background-color: #E8F5E9; -fx-text-fill: #1B5E20;");
            btnMas.setOnAction(e -> { e.consume(); incrementarDetalleDirecto(df); });

            Region spacerCtrl = new Region();
            HBox.setHgrow(spacerCtrl, Priority.ALWAYS);

            controlsRow.getChildren().addAll(btnMenos, qty, btnMas, spacerCtrl);

            
            int cantExtrasLinea = df.getExtras().stream().mapToInt(ExtraSeleccionado::getCantidadExtra).sum();
            Button btnExtras = new Button(cantExtrasLinea > 0 ? ("✨ Extras (" + cantExtrasLinea + ")") : "✨ Extras");
            btnExtras.setStyle(cantExtrasLinea > 0
                    ? "-fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 3 8; -fx-cursor: hand; -fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-radius: 6; -fx-text-fill: #7A5C00;"
                    : "-fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 3 8; -fx-cursor: hand; -fx-background-color: #F5F5F5; -fx-border-color: #CCCCCC; -fx-border-radius: 6; -fx-text-fill: #333333;");
            btnExtras.setOnAction(e -> {
                e.consume();
                abrirExtrasParaLineaCarrito(df);
            });
            controlsRow.getChildren().add(btnExtras);
            

            Button btnQuitar = new Button("🗑");
            btnQuitar.setStyle(estiloMini + "-fx-background-color: #FFEBEE; -fx-text-fill: #C62828;");
            btnQuitar.setOnAction(e -> { e.consume(); quitarDetalleDirecto(df); });
            controlsRow.getChildren().add(btnQuitar);

            itemContainer.getChildren().addAll(topRow, controlsRow);
            itemContainer.setOnMouseClicked(e -> {
                detalleSeleccionadoEnCarrito = df;
                actualizarVistaCarrito();
            });

            vBoxCarrito.getChildren().add(itemContainer);
        }
        lblTotal.setText(String.format("%.2f", facturaActual.getTotal()));
    }

    private void acumularConsumoCarrito(Map<Integer, Integer> prodDirectos, Map<String, Double> insumos,
                                        DetalleFactura detalleOmitirExtras, boolean omitirSoloExtras) {
        for (DetalleFactura df : facturaActual.getDetalles()) {
            registrarConsumoProducto(df.getProducto(), df.getCantidad(), prodDirectos, insumos);

            boolean saltarExtras = (omitirSoloExtras && df == detalleOmitirExtras);
            if (!saltarExtras && df.tieneExtras()) {
                for (ExtraSeleccionado ex : df.getExtras()) {
                    insumos.merge(ex.getCodigoInsumo(), ex.getConsumoInsumoPorUnidad() * df.getCantidad(), Double::sum);
                }
            }
        }
    }

    private int calcularDisponibilidadEnVivo(Producto p) {
        Map<Integer, Integer> prodDirectosAtrapados = new HashMap<>();
        Map<String, Double> insumosAtrapados = new HashMap<>();
        acumularConsumoCarrito(prodDirectosAtrapados, insumosAtrapados, null, false);
        return calcularMaximoPosible(p, prodDirectosAtrapados, insumosAtrapados);
    }

    private void registrarConsumoProducto(Producto p, int cantidad, Map<Integer, Integer> prodDirectos, Map<String, Double> insumos) {
        if (p.isPromocion()) {
            Promocion promo = (Promocion) p;
            for (DetalleCombo dc : promo.getProductosCombo()) {
                registrarConsumoProducto(dc.getProducto(), cantidad * dc.getCantidad(), prodDirectos, insumos);
            }
        } else if (p.tieneReceta() && p.getReceta() != null) {
            for (Map.Entry<String, Double> entry : p.getReceta().getIngredientes().entrySet()) {
                insumos.merge(entry.getKey(), entry.getValue() * cantidad, Double::sum);
            }
        } else {
            prodDirectos.merge(p.getId(), cantidad, Integer::sum);
        }
    }

    private int calcularMaximoPosible(Producto p, Map<Integer, Integer> prodDirectos, Map<String, Double> insumos) {
        if (p.isPromocion()) {
            Promocion promo = (Promocion) p;
            int maxCombos = Integer.MAX_VALUE;
            for (DetalleCombo dc : promo.getProductosCombo()) {
                int disp = calcularMaximoPosible(dc.getProducto(), prodDirectos, insumos);
                int posibles = disp / dc.getCantidad();
                if (posibles < maxCombos) maxCombos = posibles;
            }
            return maxCombos == Integer.MAX_VALUE ? 0 : maxCombos;

        } else if (p.tieneReceta() && p.getReceta() != null) {
            int maxPlatos = Integer.MAX_VALUE;
            if (p.getReceta().getIngredientes().isEmpty()) return (int) p.getStock();

            for (Map.Entry<String, Double> entry : p.getReceta().getIngredientes().entrySet()) {
                String cod = entry.getKey();
                double cantNec = entry.getValue();
                if (cantNec <= 0) continue;

                double stockReal = 0;
                Insumo ins = App.attizos.getInventario().getInventarioInsumos().get(cod);
                if (ins != null && !ins.isVencido()) stockReal = ins.getStockActual();

                double reservado = insumos.getOrDefault(cod, 0.0);
                double libre = Math.max(0.0, stockReal - reservado);

                int porciones = (int) Math.floor((libre / cantNec) + 0.0001);
                if (porciones < maxPlatos) maxPlatos = porciones;
            }
            return maxPlatos == Integer.MAX_VALUE ? 0 : maxPlatos;
        } else {
            int reservado = prodDirectos.getOrDefault(p.getId(), 0);
            int libre = (int) p.getStock() - reservado;
            return Math.max(libre, 0);
        }
    }

    private void descontarStockProductoFisico(Producto p, int cant) {
        if (p.tieneReceta() && p.getReceta() != null) {
            for (Map.Entry<String, Double> entry : p.getReceta().getIngredientes().entrySet()) {
                Insumo ins = App.attizos.getInventario().getInventarioInsumos().get(entry.getKey());
                if (ins != null) ins.setStockActual(Math.max(0.0, ins.getStockActual() - (entry.getValue() * cant)));
            }
        } else {
            p.reducirStock(cant);
        }
    }

    private boolean esPromocionValidaHoy(Promocion promo) {
        LocalDate hoy = LocalDate.now();
        if (promo.getFechaInicio() != null && hoy.isBefore(promo.getFechaInicio())) return false;
        if (promo.getFechaFin() != null && hoy.isAfter(promo.getFechaFin())) return false;

        if (promo.getDiasValidos() == null || promo.getDiasValidos().equals("Todos") || promo.getDiasValidos().trim().isEmpty()) {
            return true;
        }
        int diaActual = hoy.getDayOfWeek().getValue();
        String[] diasPermitidos = promo.getDiasValidos().split(",");
        for (String d : diasPermitidos) {
            if (d.trim().equals(String.valueOf(diaActual))) {
                return true;
            }
        }
        return false;
    }

    private static class TarjetaCatalogoRef {
        final String nombreVisible;
        final List<Producto> variantes;
        final boolean esPromocion;
        final VBox card;
        final Label lblStock;
        final Label lblBadgeCarrito;

        TarjetaCatalogoRef(String nombreVisible, List<Producto> variantes, boolean esPromocion,
                           VBox card, Label lblStock, Label lblBadgeCarrito) {
            this.nombreVisible = nombreVisible;
            this.variantes = variantes;
            this.esPromocion = esPromocion;
            this.card = card;
            this.lblStock = lblStock;
            this.lblBadgeCarrito = lblBadgeCarrito;
        }
    }
}