package Attizos.Frontend;

import Attizos.Backend.Attizos.DetalleCombo;
import Attizos.Backend.Attizos.DetalleFactura;
import Attizos.Backend.Attizos.ExtraSeleccionado;
import Attizos.Backend.Attizos.Insumo;
import Attizos.Backend.Attizos.Producto;
import Attizos.Backend.Attizos.Promocion;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class ModalSeleccionProducto {

    public interface AccionesCarritoModal {
        void incrementar(DetalleFactura detalle);
        void reducir(DetalleFactura detalle);
        void quitar(DetalleFactura detalle);
    }

    public static class EstadoStockVivo {
        public final Map<Integer, Integer> prodReservados;
        public final Map<String, Double> insumosReservados;
        public final Map<Integer, Integer> enCarritoPorProducto;
        public final List<DetalleFactura> lineasEnCarrito;

        public EstadoStockVivo(Map<Integer, Integer> prodReservados,
                               Map<String, Double> insumosReservados,
                               Map<Integer, Integer> enCarritoPorProducto) {
            this(prodReservados, insumosReservados, enCarritoPorProducto, Collections.emptyList());
        }

        public EstadoStockVivo(Map<Integer, Integer> prodReservados,
                               Map<String, Double> insumosReservados,
                               Map<Integer, Integer> enCarritoPorProducto,
                               List<DetalleFactura> lineasEnCarrito) {
            this.prodReservados = prodReservados != null ? prodReservados : Collections.emptyMap();
            this.insumosReservados = insumosReservados != null ? insumosReservados : Collections.emptyMap();
            this.enCarritoPorProducto = enCarritoPorProducto != null ? enCarritoPorProducto : Collections.emptyMap();
            this.lineasEnCarrito = lineasEnCarrito != null ? new ArrayList<>(lineasEnCarrito) : Collections.emptyList();
        }
    }

    public static class ResultadoSeleccion {
        private final Producto producto;
        private final List<ExtraSeleccionado> extras;
        private final boolean aplicarSoloAUnaUnidad;

        public ResultadoSeleccion(Producto producto, List<ExtraSeleccionado> extras, boolean aplicarSoloAUnaUnidad) {
            this.producto = producto;
            this.extras = extras;
            this.aplicarSoloAUnaUnidad = aplicarSoloAUnaUnidad;
        }

        public Producto getProducto() { return producto; }
        public List<ExtraSeleccionado> getExtras() { return extras; }
        public boolean isAplicarSoloAUnaUnidad() { return aplicarSoloAUnaUnidad; }
    }

    private static class ComponenteCombo {
        final int indice;
        final Producto producto;
        final String etiqueta;
        final boolean permiteExtras;

        ComponenteCombo(int indice, Producto producto, String etiqueta, boolean permiteExtras) {
            this.indice = indice;
            this.producto = producto;
            this.etiqueta = etiqueta;
            this.permiteExtras = permiteExtras;
        }
    }

    private static final double ANCHO_PANEL_IZQUIERDO = 475.0;
    private static final double ANCHO_PANEL_EXTRAS = 305.0;
    private static final double ALTO_MODAL_COMPLETO = 515.0;
    private static final double ANCHO_SOLO_EXTRAS = 430.0;
    private static final double ALTO_SOLO_EXTRAS = 475.0;

    private final boolean soloExtras;
    private final boolean modoPromocion;
    private final Promocion promocionObjetivo;
    private final String nombreTitulo;
    private final List<Producto> variantes;
    private final int cantidadLineaOriginal;
    private final List<ExtraSeleccionado> extrasOriginales;
    private final Supplier<EstadoStockVivo> proveedorStock;
    private final BiFunction<Producto, List<ExtraSeleccionado>, Boolean> onAgregarDirecto;
    private final AccionesCarritoModal accionesCarrito;
    private final Map<String, Insumo> inventario;

    private Map<Integer, Integer> prodReservados = Collections.emptyMap();
    private Map<String, Double> insumosReservadosBase = Collections.emptyMap();
    private Map<Integer, Integer> enCarritoPorProducto = Collections.emptyMap();
    private List<DetalleFactura> lineasEnCarrito = Collections.emptyList();

    // Estado para productos normales / tamaños
    private Producto productoSeleccionado;
    private final Map<String, Integer> extrasElegidos = new LinkedHashMap<>();

    // Estado para promociones (extras independientes por componente del combo)
    private final List<ComponenteCombo> componentesCombo = new ArrayList<>();
    private final Map<Integer, Map<String, Integer>> extrasPorComponente = new LinkedHashMap<>();
    private ComponenteCombo componenteActivo = null;
    private final Map<Integer, VBox> tarjetasComponente = new LinkedHashMap<>();
    private final Map<Integer, Label> badgesExtrasComponente = new LinkedHashMap<>();
    private Label lblStockPromoHeader;
    private Button btnRapidoPromoSinExtras;
    private Button btnRestarRapidoPromo;
    private Label lblComponenteEnPanelExtras;

    private boolean extrasDesplegado = false;
    private boolean confirmado = false;
    private boolean aplicarSoloAUna = true;

    private String categoriaExtraActiva = "Todos";
    private final List<String> categoriasExtrasDisponibles = new ArrayList<>();
    private final Map<String, Button> botonesCategoriaExtra = new LinkedHashMap<>();

    private double xOffset = 0;
    private double yOffset = 0;

    private Stage stage;
    private VBox root;
    private Label lblEstadoCarrito;
    private PauseTransition animacionEstado;
    private Button btnToggleExtras;

    private VBox panelDerechoExtras;
    private ScrollPane spCategoriasExtras;
    private HBox hboxCategoriasExtras;
    private VBox vboxListaExtras;
    private TextField txtBuscarExtra;

    private VBox vboxResumenUnidad;
    private Button btnLimpiarExtrasResumen;
    private CheckBox chkSoloUnaUnidad;

    private Label lblDesglosePrecio;
    private Label lblTotalModal;
    private Button btnCerrarListo;
    private Button btnAccionPrincipal;

    private final Map<Producto, VBox> tarjetasTamano = new LinkedHashMap<>();
    private final Map<Producto, Label> labelsStockTamano = new LinkedHashMap<>();
    private final Map<Producto, Label> badgesTamano = new LinkedHashMap<>();
    private final Map<Producto, Button> botonesRapidoTamano = new LinkedHashMap<>();
    private final Map<Producto, Button> botonesRestarTamano = new LinkedHashMap<>();

    private ModalSeleccionProducto(boolean soloExtras, boolean modoPromocion, Promocion promocionObjetivo,
                                   String nombreTitulo, List<Producto> variantes,
                                   int cantidadLineaOriginal, List<ExtraSeleccionado> extrasOriginales,
                                   Supplier<EstadoStockVivo> proveedorStock,
                                   BiFunction<Producto, List<ExtraSeleccionado>, Boolean> onAgregarDirecto,
                                   AccionesCarritoModal accionesCarrito,
                                   Map<String, Insumo> inventario) {
        this.soloExtras = soloExtras;
        this.modoPromocion = modoPromocion;
        this.promocionObjetivo = promocionObjetivo;
        this.nombreTitulo = nombreTitulo;
        this.variantes = variantes;
        this.cantidadLineaOriginal = Math.max(1, cantidadLineaOriginal);
        this.extrasOriginales = extrasOriginales != null ? extrasOriginales : Collections.emptyList();
        this.proveedorStock = proveedorStock;
        this.onAgregarDirecto = onAgregarDirecto;
        this.accionesCarrito = accionesCarrito;
        this.inventario = inventario != null ? inventario : Collections.emptyMap();

        recargarStockDesdeCarrito();

        if (this.modoPromocion && this.promocionObjetivo != null) {
            this.productoSeleccionado = this.promocionObjetivo;
            inicializarComponentesPromocion();
            cargarExtrasExistentesEnComponentes();
        } else {
            for (ExtraSeleccionado ex : this.extrasOriginales) {
                if (ex != null && ex.getCantidadExtra() > 0) {
                    extrasElegidos.put(ex.getCodigoInsumo(), ex.getCantidadExtra());
                }
            }
        }
    }

    /**
     * Sobrecarga compatible (sin acciones de reducción en carrito).
     */
    public static void mostrarSelectorTamanosYExtrasEnVivo(
            Window owner,
            String nombreProducto,
            List<Producto> variantes,
            Supplier<EstadoStockVivo> proveedorStock,
            BiFunction<Producto, List<ExtraSeleccionado>, Boolean> onAgregarDirecto,
            Map<String, Insumo> inventario) {
        mostrarSelectorTamanosYExtrasEnVivo(owner, nombreProducto, variantes, proveedorStock, onAgregarDirecto, null, inventario);
    }

    /**
     * Selector completo para productos con tamaños:
     * tamaños horizontales, extras desplegables a la derecha y control en vivo del carrito.
     */
    public static void mostrarSelectorTamanosYExtrasEnVivo(
            Window owner,
            String nombreProducto,
            List<Producto> variantes,
            Supplier<EstadoStockVivo> proveedorStock,
            BiFunction<Producto, List<ExtraSeleccionado>, Boolean> onAgregarDirecto,
            AccionesCarritoModal accionesCarrito,
            Map<String, Insumo> inventario) {

        ModalSeleccionProducto modal = new ModalSeleccionProducto(
                false, false, null, nombreProducto, variantes, 1, null, proveedorStock, onAgregarDirecto, accionesCarrito, inventario
        );
        modal.mostrar(owner);
    }

    /**
     * Selector completo para Promociones / Combos (desde el catálogo de Ventas):
     * permite elegir extras de forma independiente para cada producto dentro del combo,
     * agregar rápido sin extras, y reducir/quitar combos ya agregados sin cerrar el modal.
     */
    public static void mostrarSelectorPromocionYExtrasEnVivo(
            Window owner,
            Promocion promocion,
            Supplier<EstadoStockVivo> proveedorStock,
            BiFunction<Producto, List<ExtraSeleccionado>, Boolean> onAgregarDirecto,
            AccionesCarritoModal accionesCarrito,
            Map<String, Insumo> inventario) {

        if (promocion == null) return;
        ModalSeleccionProducto modal = new ModalSeleccionProducto(
                false, true, promocion, promocion.getNombre(), Collections.singletonList(promocion),
                1, null, proveedorStock, onAgregarDirecto, accionesCarrito, inventario
        );
        modal.mostrar(owner);
    }

    /**
     * Modo solo extras desde una línea existente de producto individual en el carrito.
     */
    public static Optional<ResultadoSeleccion> mostrarSelectorSoloExtras(
            Window owner,
            Producto producto,
            List<ExtraSeleccionado> extrasActuales,
            int cantidadLinea,
            Map<Integer, Integer> prodReservados,
            Map<String, Double> insumosSinExtrasDeEstaLinea,
            Map<String, Insumo> inventario) {

        EstadoStockVivo estadoFijo = new EstadoStockVivo(prodReservados, insumosSinExtrasDeEstaLinea, Collections.emptyMap());
        ModalSeleccionProducto modal = new ModalSeleccionProducto(
                true, false, null,
                producto.getNombreConTamano(),
                Collections.singletonList(producto),
                cantidadLinea,
                extrasActuales,
                () -> estadoFijo,
                null,
                null,
                inventario
        );
        modal.productoSeleccionado = producto;
        return modal.mostrar(owner);
    }

    /**
     * Modo edición de extras por componente para una Promoción que ya está en el carrito.
     */
    public static Optional<ResultadoSeleccion> mostrarSelectorExtrasPromocionCarrito(
            Window owner,
            Promocion promocion,
            List<ExtraSeleccionado> extrasActuales,
            int cantidadLinea,
            Map<Integer, Integer> prodReservados,
            Map<String, Double> insumosSinExtrasDeEstaLinea,
            Map<String, Insumo> inventario) {

        if (promocion == null) return Optional.empty();
        EstadoStockVivo estadoFijo = new EstadoStockVivo(prodReservados, insumosSinExtrasDeEstaLinea, Collections.emptyMap());
        ModalSeleccionProducto modal = new ModalSeleccionProducto(
                true, true, promocion,
                promocion.getNombre(),
                Collections.singletonList(promocion),
                cantidadLinea,
                extrasActuales,
                () -> estadoFijo,
                null,
                null,
                inventario
        );
        return modal.mostrar(owner);
    }

    // =========================================================================
    // INICIALIZACIÓN DE COMPONENTES DE PROMOCIÓN
    // =========================================================================
    private void inicializarComponentesPromocion() {
        componentesCombo.clear();
        extrasPorComponente.clear();
        if (promocionObjetivo == null || promocionObjetivo.getProductosCombo() == null) return;

        // Contar cuántas veces aparece cada producto en el combo (para decidir si numerar #1, #2...)
        Map<String, Integer> totalPorNombre = new HashMap<>();
        boolean hayAlgunoConReceta = false;
        for (DetalleCombo dc : promocionObjetivo.getProductosCombo()) {
            if (dc == null || dc.getProducto() == null || dc.getCantidad() <= 0) continue;
            String nom = dc.getProducto().getNombreConTamano();
            totalPorNombre.merge(nom, dc.getCantidad(), Integer::sum);
            if (dc.getProducto().tieneReceta()) hayAlgunoConReceta = true;
        }

        // Ordenar: primero productos con receta (preparables), al final sellados/bebidas
        List<DetalleCombo> ordenados = new ArrayList<>();
        for (DetalleCombo dc : promocionObjetivo.getProductosCombo()) {
            if (dc != null && dc.getProducto() != null && dc.getCantidad() > 0) {
                ordenados.add(dc);
            }
        }
        ordenados.sort((a, b) -> Boolean.compare(b.getProducto().tieneReceta(), a.getProducto().tieneReceta()));

        Map<String, Integer> contadorPorNombre = new HashMap<>();
        int idx = 0;
        for (DetalleCombo dc : ordenados) {
            Producto sub = dc.getProducto();
            String nom = sub.getNombreConTamano();
            int totalEste = totalPorNombre.getOrDefault(nom, 1);
            boolean permiteEx = sub.tieneReceta() || !hayAlgunoConReceta;

            for (int c = 0; c < dc.getCantidad(); c++) {
                int num = contadorPorNombre.merge(nom, 1, Integer::sum);
                String etiqueta = totalEste > 1 ? (nom + " #" + num) : nom;
                ComponenteCombo comp = new ComponenteCombo(idx, sub, etiqueta, permiteEx);
                componentesCombo.add(comp);
                extrasPorComponente.put(idx, new LinkedHashMap<>());
                if (componenteActivo == null && permiteEx) {
                    componenteActivo = comp;
                }
                idx++;
            }
        }

        if (componenteActivo == null && !componentesCombo.isEmpty()) {
            componenteActivo = componentesCombo.get(0);
        }
    }

    private void cargarExtrasExistentesEnComponentes() {
        if (extrasOriginales.isEmpty() || componentesCombo.isEmpty()) return;

        for (ExtraSeleccionado ex : extrasOriginales) {
            if (ex == null || ex.getCantidadExtra() <= 0) continue;
            String nomGuardado = ex.getNombreInsumo() != null ? ex.getNombreInsumo().trim() : "";

            ComponenteCombo destino = null;
            for (ComponenteCombo comp : componentesCombo) {
                String sufijo = "[" + comp.etiqueta + "]";
                if (nomGuardado.toLowerCase().endsWith(sufijo.toLowerCase())) {
                    destino = comp;
                    break;
                }
            }
            if (destino == null) {
                destino = componenteActivo != null ? componenteActivo : componentesCombo.get(0);
            }
            extrasPorComponente
                    .computeIfAbsent(destino.indice, k -> new LinkedHashMap<>())
                    .merge(ex.getCodigoInsumo(), ex.getCantidadExtra(), Integer::sum);
        }
    }

    private void recargarStockDesdeCarrito() {
        EstadoStockVivo estado = proveedorStock != null ? proveedorStock.get() : null;
        if (estado != null) {
            this.prodReservados = estado.prodReservados;
            this.insumosReservadosBase = estado.insumosReservados;
            this.enCarritoPorProducto = estado.enCarritoPorProducto;
            this.lineasEnCarrito = estado.lineasEnCarrito;
        }
    }

    private Optional<ResultadoSeleccion> mostrar(Window owner) {
        stage = new Stage();
        if (owner != null) stage.initOwner(owner);
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.initStyle(StageStyle.TRANSPARENT);

        boolean usarSplitDerecho = !soloExtras || modoPromocion;
        double anchoInicial;
        double altoFijo;
        if (soloExtras && !modoPromocion) {
            anchoInicial = ANCHO_SOLO_EXTRAS;
            altoFijo = ALTO_SOLO_EXTRAS;
        } else if (soloExtras && modoPromocion) {
            extrasDesplegado = true;
            anchoInicial = ANCHO_PANEL_IZQUIERDO + ANCHO_PANEL_EXTRAS;
            altoFijo = ALTO_MODAL_COMPLETO + 24;
        } else {
            anchoInicial = ANCHO_PANEL_IZQUIERDO;
            altoFijo = ALTO_MODAL_COMPLETO;
        }

        root = new VBox(0);
        root.setMinSize(anchoInicial, altoFijo);
        root.setPrefSize(anchoInicial, altoFijo);
        root.setMaxSize(anchoInicial, altoFijo);
        root.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #DAA520; -fx-border-width: 2; " +
                      "-fx-border-radius: 16; -fx-background-radius: 16; " +
                      "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.24), 22, 0, 0, 7);");

        // 1. Barra superior arrastrable
        HBox topBar = new HBox(10);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(9, 12, 9, 16));
        topBar.setStyle("-fx-background-color: #F6F3EA; -fx-background-radius: 14 14 0 0;");

        String tituloBarra = modoPromocion
                ? (soloExtras ? "✨ Extras de la Promoción" : "🎁 Configurar Promoción y Extras")
                : (soloExtras ? "✨ Extras del Producto" : "🍽 Seleccionar Tamaño");
        Label lblTop = new Label(tituloBarra);
        lblTop.setStyle("-fx-text-fill: #666666; -fx-font-weight: bold; -fx-font-size: 12px;");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        if (!soloExtras) {
            lblEstadoCarrito = new Label();
            lblEstadoCarrito.setMinWidth(Region.USE_PREF_SIZE);
            topBar.getChildren().addAll(lblTop, topSpacer, lblEstadoCarrito);
        } else {
            topBar.getChildren().addAll(lblTop, topSpacer);
        }

        Button btnCerrarTop = new Button("✖");
        btnCerrarTop.setMinWidth(Region.USE_PREF_SIZE);
        btnCerrarTop.setStyle("-fx-background-color: transparent; -fx-text-fill: #ff4c4c; -fx-font-weight: bold; -fx-font-size: 14px; -fx-cursor: hand; -fx-padding: 1 6;");
        btnCerrarTop.setOnAction(e -> stage.close());
        topBar.getChildren().add(btnCerrarTop);

        topBar.setOnMousePressed(e -> { xOffset = e.getSceneX(); yOffset = e.getSceneY(); });
        topBar.setOnMouseDragged(e -> { stage.setX(e.getScreenX() - xOffset); stage.setY(e.getScreenY() - yOffset); });

        // 2. Contenido principal
        if (!usarSplitDerecho) {
            VBox vistaSoloExtras = construirVistaSoloExtras();
            VBox.setVgrow(vistaSoloExtras, Priority.ALWAYS);
            root.getChildren().addAll(topBar, vistaSoloExtras);
        } else {
            HBox splitBody = new HBox(0);
            VBox.setVgrow(splitBody, Priority.ALWAYS);

            VBox panelIzquierdo = modoPromocion
                    ? construirPanelIzquierdoPromocion()
                    : construirPanelIzquierdoCompleto();

            panelDerechoExtras = construirPanelDerechoExtras();
            panelDerechoExtras.setVisible(extrasDesplegado);
            panelDerechoExtras.setManaged(extrasDesplegado);

            splitBody.getChildren().addAll(panelIzquierdo, panelDerechoExtras);
            root.getChildren().addAll(topBar, splitBody);
        }

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        try {
            String css = getClass().getResource("/css/style.css").toExternalForm();
            scene.getStylesheets().add(css);
        } catch (Exception ignored) {}

        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                stage.close();
                e.consume();
            } else if (e.getCode() == KeyCode.ENTER && e.isControlDown() && btnAccionPrincipal != null && !btnAccionPrincipal.isDisabled()) {
                btnAccionPrincipal.fire();
                e.consume();
            }
        });

        stage.setScene(scene);

        if (modoPromocion) {
            refrescarEstadoPromocionEnVivo();
            if (!soloExtras) actualizarContadorEnOrden(null, true);
            actualizarBotonToggleExtras();
            actualizarEtiquetaComponenteEnPanelExtras();
            renderizarResumenYCarrito();
        } else if (!soloExtras) {
            preseleccionarPrimerTamanoDisponible();
            refrescarTarjetasTamanoEnVivo();
            actualizarContadorEnOrden(null, true);
            actualizarBotonToggleExtras();
            renderizarResumenYCarrito();
        }
        renderizarListaExtrasCompacta();
        actualizarResumenPrecio();

        stage.showAndWait();

        if (!confirmado || productoSeleccionado == null) {
            return Optional.empty();
        }
        return Optional.of(new ResultadoSeleccion(
                productoSeleccionado,
                construirListaExtrasSeleccionados(),
                soloExtras && cantidadLineaOriginal > 1 && aplicarSoloAUna
        ));
    }

    // =========================================================================
    // MODO PROMOCIÓN: PANEL IZQUIERDO (Componentes del combo + Resumen + Carrito)
    // =========================================================================
    private VBox construirPanelIzquierdoPromocion() {
        VBox panel = new VBox(0);
        panel.setMinWidth(ANCHO_PANEL_IZQUIERDO - 4);
        panel.setPrefWidth(ANCHO_PANEL_IZQUIERDO - 4);
        panel.setMaxWidth(ANCHO_PANEL_IZQUIERDO - 4);

        // Encabezado con nombre del combo, precio base y controles rápidos
        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 4, 16));

        VBox titulosPromo = new VBox(2);
        titulosPromo.setMinWidth(0);

        Label lblNombre = new Label("✨ " + nombreTitulo);
        lblNombre.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #FF4B2B;");
        lblNombre.setWrapText(true);

        HBox subInfo = new HBox(8);
        subInfo.setAlignment(Pos.CENTER_LEFT);
        Label lblPrecioBasePromo = new Label("Bs. " + String.format("%.2f", promocionObjetivo.getPrecio()));
        lblPrecioBasePromo.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #111111;");
        lblStockPromoHeader = new Label();
        subInfo.getChildren().addAll(lblPrecioBasePromo, lblStockPromoHeader);

        titulosPromo.getChildren().addAll(lblNombre, subInfo);
        HBox.setHgrow(titulosPromo, Priority.ALWAYS);

        header.getChildren().add(titulosPromo);

        if (!soloExtras) {
            btnRestarRapidoPromo = new Button("−");
            btnRestarRapidoPromo.setMinSize(26, 28);
            btnRestarRapidoPromo.setPrefSize(26, 28);
            btnRestarRapidoPromo.setTooltip(new Tooltip("Quitar 1 combo del carrito"));
            btnRestarRapidoPromo.setStyle("-fx-background-color: #FFEBEE; -fx-border-color: #EF9A9A; -fx-border-radius: 7; -fx-background-radius: 7; -fx-text-fill: #C62828; -fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 0; -fx-cursor: hand;");
            btnRestarRapidoPromo.setVisible(false);
            btnRestarRapidoPromo.setManaged(false);
            btnRestarRapidoPromo.setOnAction(e -> reducirUnaUnidadDeTamano(promocionObjetivo));

            btnRapidoPromoSinExtras = new Button("⚡+1");
            btnRapidoPromoSinExtras.setMinWidth(Region.USE_PREF_SIZE);
            btnRapidoPromoSinExtras.setTooltip(new Tooltip("Agregar 1 combo normal (sin extras) al instante"));
            btnRapidoPromoSinExtras.setStyle("-fx-background-color: #E8F5E9; -fx-border-color: #A5D6A7; -fx-border-radius: 8; -fx-background-radius: 8; -fx-text-fill: #1B5E20; -fx-font-size: 11.5px; -fx-font-weight: bold; -fx-padding: 5 9; -fx-cursor: hand;");
            btnRapidoPromoSinExtras.setOnAction(e -> agregarUnidadYSeguir(promocionObjetivo, false));

            btnToggleExtras = new Button("✨ Extras ▸");
            btnToggleExtras.setMinWidth(Region.USE_PREF_SIZE);
            btnToggleExtras.setOnAction(e -> alternarPanelExtrasDerecho());

            header.getChildren().addAll(btnRestarRapidoPromo, btnRapidoPromoSinExtras, btnToggleExtras);
        }

        // Sección de componentes del combo (tarjetas horizontales con scroll)
        VBox seccionComponentes = new VBox(5);
        seccionComponentes.setPadding(new Insets(4, 16, 8, 16));

        HBox titComp = new HBox(6);
        titComp.setAlignment(Pos.CENTER_LEFT);
        Label lblSecComp = new Label("PRODUCTOS DEL COMBO");
        lblSecComp.setStyle("-fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: #8A6400;");
        Label lblTipComp = new Label("•  Elige a cuál producto ponerle extras");
        lblTipComp.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #777777;");
        titComp.getChildren().addAll(lblSecComp, lblTipComp);

        HBox hboxComponentes = new HBox(10);
        hboxComponentes.setAlignment(Pos.CENTER_LEFT);
        hboxComponentes.setPadding(new Insets(4, 2, 6, 2));

        tarjetasComponente.clear();
        badgesExtrasComponente.clear();
        for (ComponenteCombo comp : componentesCombo) {
            VBox cardComp = crearTarjetaComponenteCombo(comp);
            hboxComponentes.getChildren().add(cardComp);
        }

        ScrollPane spComp = new ScrollPane(hboxComponentes);
        spComp.setFitToHeight(true);
        spComp.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        spComp.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        spComp.setMinHeight(154);
        spComp.setPrefHeight(158);
        spComp.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        configurarScrollHorizontalConRueda(spComp, hboxComponentes);

        seccionComponentes.getChildren().addAll(titComp, spComp);

        // Sección central: Resumen del combo + En el carrito
        VBox seccionResumen = construirSeccionResumenCentral("CONFIGURANDO ESTE COMBO");

        // Footer
        VBox footer = construirFooterIzquierdo();

        panel.getChildren().addAll(header, seccionComponentes, seccionResumen, footer);
        return panel;
    }

    private VBox crearTarjetaComponenteCombo(ComponenteCombo comp) {
        VBox card = new VBox(4);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(8, 7, 8, 7));
        card.setMinWidth(134);
        card.setPrefWidth(134);
        card.setMaxWidth(134);

        Label lblBadgeEx = new Label();
        lblBadgeEx.setStyle("-fx-background-color: #DAA520; -fx-text-fill: #FFFFFF; -fx-font-size: 10px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-padding: 1 6;");
        lblBadgeEx.setVisible(false);
        lblBadgeEx.setManaged(false);

        ImageView img = new ImageView(UtilidadesImagen.obtenerImagenOptimizada(comp.producto.getImagenURL()));
        img.setFitHeight(52);
        img.setFitWidth(52);
        img.setPreserveRatio(true);

        StackPane imgWrap = new StackPane(img, lblBadgeEx);
        StackPane.setAlignment(lblBadgeEx, Pos.TOP_RIGHT);

        Label lblNom = new Label(comp.etiqueta);
        lblNom.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #111111;");
        lblNom.setWrapText(true);
        lblNom.setTextAlignment(TextAlignment.CENTER);
        lblNom.setMaxWidth(120);

        Label lblEstadoComp = new Label(comp.permiteExtras ? "Acepta extras" : "Sin extras");
        lblEstadoComp.setStyle(comp.permiteExtras
                ? "-fx-background-color: #EEF2FF; -fx-text-fill: #3730A3; -fx-padding: 1 7; -fx-background-radius: 8; -fx-font-size: 9.5px; -fx-font-weight: bold;"
                : "-fx-background-color: #F3F4F6; -fx-text-fill: #888888; -fx-padding: 1 7; -fx-background-radius: 8; -fx-font-size: 9.5px; -fx-font-weight: bold;");

        card.getChildren().addAll(imgWrap, lblNom, lblEstadoComp);

        if (!comp.permiteExtras) {
            card.setDisable(true);
            card.setOpacity(0.55);
            card.setStyle("-fx-background-color: #FAFAFA; -fx-border-color: #E5E7EB; -fx-border-width: 1; -fx-border-radius: 12; -fx-background-radius: 12;");
        } else {
            card.setOnMouseClicked(e -> {
                seleccionarComponenteCombo(comp);
                if (!soloExtras && !extrasDesplegado) {
                    alternarPanelExtrasDerecho();
                }
            });
        }

        tarjetasComponente.put(comp.indice, card);
        badgesExtrasComponente.put(comp.indice, lblBadgeEx);
        return card;
    }

    private void seleccionarComponenteCombo(ComponenteCombo comp) {
        if (comp == null || !comp.permiteExtras) return;
        this.componenteActivo = comp;
        actualizarBordesYBadgesComponentes();
        actualizarEtiquetaComponenteEnPanelExtras();
        renderizarListaExtrasCompacta();
        renderizarResumenYCarrito();
    }

    private void actualizarBordesYBadgesComponentes() {
        for (ComponenteCombo comp : componentesCombo) {
            VBox card = tarjetasComponente.get(comp.indice);
            Label badge = badgesExtrasComponente.get(comp.indice);
            if (card == null) continue;

            if (comp.permiteExtras) {
                boolean activo = (componenteActivo != null && componenteActivo.indice == comp.indice);
                card.setStyle(activo
                        ? "-fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-width: 2.3; -fx-border-radius: 12; -fx-background-radius: 12; -fx-cursor: hand;"
                        : "-fx-background-color: #FFFFFF; -fx-border-color: #E0E0E0; -fx-border-width: 1.2; -fx-border-radius: 12; -fx-background-radius: 12; -fx-cursor: hand;");
            }

            if (badge != null) {
                int cantEx = contarExtrasEnMapa(extrasPorComponente.get(comp.indice));
                badge.setVisible(cantEx > 0);
                badge.setManaged(cantEx > 0);
                if (cantEx > 0) badge.setText("+" + cantEx);
            }
        }
    }

    private void actualizarEtiquetaComponenteEnPanelExtras() {
        if (lblComponenteEnPanelExtras == null) return;
        if (modoPromocion && componenteActivo != null) {
            lblComponenteEnPanelExtras.setText("Para: " + componenteActivo.etiqueta);
            lblComponenteEnPanelExtras.setVisible(true);
            lblComponenteEnPanelExtras.setManaged(true);
        } else {
            lblComponenteEnPanelExtras.setVisible(false);
            lblComponenteEnPanelExtras.setManaged(false);
        }
    }

    private void refrescarEstadoPromocionEnVivo() {
        if (promocionObjetivo == null) return;
        int disp = calcularDisponibilidadPromocion(promocionObjetivo);
        boolean disponible = disp > 0;
        int enOrden = enCarritoPorProducto.getOrDefault(promocionObjetivo.getId(), 0);

        if (lblStockPromoHeader != null) {
            lblStockPromoHeader.setText(disponible ? ("• Disp: " + disp) : "• AGOTADO");
            lblStockPromoHeader.setStyle(disponible
                    ? "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #218c4e;"
                    : "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #ff4c4c;");
        }
        if (btnRapidoPromoSinExtras != null) {
            btnRapidoPromoSinExtras.setDisable(!disponible);
        }
        if (btnRestarRapidoPromo != null) {
            boolean mostrarRestar = enOrden > 0 && accionesCarrito != null;
            btnRestarRapidoPromo.setVisible(mostrarRestar);
            btnRestarRapidoPromo.setManaged(mostrarRestar);
        }
        actualizarBordesYBadgesComponentes();
    }

    // =========================================================================
    // MODO PRODUCTO CON TAMAÑOS: PANEL IZQUIERDO
    // =========================================================================
    private VBox construirPanelIzquierdoCompleto() {
        VBox panel = new VBox(0);
        panel.setMinWidth(ANCHO_PANEL_IZQUIERDO - 4);
        panel.setPrefWidth(ANCHO_PANEL_IZQUIERDO - 4);
        panel.setMaxWidth(ANCHO_PANEL_IZQUIERDO - 4);

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 6, 16));

        Label lblNombre = new Label(nombreTitulo);
        lblNombre.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #111111;");
        lblNombre.setWrapText(true);
        HBox.setHgrow(lblNombre, Priority.ALWAYS);

        btnToggleExtras = new Button("✨ Extras ▸");
        btnToggleExtras.setMinWidth(Region.USE_PREF_SIZE);
        btnToggleExtras.setOnAction(e -> alternarPanelExtrasDerecho());

        header.getChildren().addAll(lblNombre, btnToggleExtras);

        // Sección de tamaños grandes en horizontal con scroll
        VBox seccionTamanos = new VBox(5);
        seccionTamanos.setPadding(new Insets(2, 16, 8, 16));

        HBox titTam = new HBox(6);
        titTam.setAlignment(Pos.CENTER_LEFT);
        Label lblSecTam = new Label("TAMAÑOS");
        lblSecTam.setStyle("-fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: #8A6400;");
        Label lblTipTam = new Label("•  1 clic selecciona  •  Doble clic o ⚡+1 agrega");
        lblTipTam.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #777777;");
        titTam.getChildren().addAll(lblSecTam, lblTipTam);

        HBox hboxTamanos = new HBox(10);
        hboxTamanos.setAlignment(Pos.CENTER_LEFT);
        hboxTamanos.setPadding(new Insets(4, 2, 6, 2));

        for (Producto p : variantes) {
            VBox card = crearTarjetaTamanoGrande(p);
            hboxTamanos.getChildren().add(card);
        }

        ScrollPane spTamanos = new ScrollPane(hboxTamanos);
        spTamanos.setFitToHeight(true);
        spTamanos.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        spTamanos.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        spTamanos.setMinHeight(178);
        spTamanos.setPrefHeight(182);
        spTamanos.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        configurarScrollHorizontalConRueda(spTamanos, hboxTamanos);

        seccionTamanos.getChildren().addAll(titTam, spTamanos);

        VBox seccionResumen = construirSeccionResumenCentral("CONFIGURANDO AHORA");
        VBox footer = construirFooterIzquierdo();

        panel.getChildren().addAll(header, seccionTamanos, seccionResumen, footer);
        return panel;
    }

    private VBox construirSeccionResumenCentral(String tituloSeccion) {
        VBox seccionResumen = new VBox(5);
        seccionResumen.setPadding(new Insets(0, 16, 10, 16));
        VBox.setVgrow(seccionResumen, Priority.ALWAYS);

        HBox titRes = new HBox(8);
        titRes.setAlignment(Pos.CENTER_LEFT);
        Label lblRes = new Label(tituloSeccion);
        lblRes.setStyle("-fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: #8A6400;");
        Region spRes = new Region();
        HBox.setHgrow(spRes, Priority.ALWAYS);

        btnLimpiarExtrasResumen = new Button("Limpiar extras");
        btnLimpiarExtrasResumen.setStyle("-fx-background-color: transparent; -fx-text-fill: #C62828; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-padding: 0 4; -fx-cursor: hand;");
        btnLimpiarExtrasResumen.setVisible(false);
        btnLimpiarExtrasResumen.setManaged(false);
        btnLimpiarExtrasResumen.setOnAction(e -> {
            limpiarTodosLosExtrasActuales();
            if (modoPromocion) actualizarBordesYBadgesComponentes();
            renderizarListaExtrasCompacta();
            renderizarResumenYCarrito();
            actualizarBotonToggleExtras();
            actualizarResumenPrecio();
        });
        titRes.getChildren().addAll(lblRes, spRes, btnLimpiarExtrasResumen);

        vboxResumenUnidad = new VBox(5);
        vboxResumenUnidad.setPadding(new Insets(8, 10, 8, 10));

        ScrollPane spResumen = new ScrollPane(vboxResumenUnidad);
        spResumen.setFitToWidth(true);
        spResumen.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        spResumen.setStyle("-fx-background: #FFFDF7; -fx-background-color: #FFFDF7; -fx-border-color: #EAE2CC; -fx-border-radius: 10; -fx-background-radius: 10;");
        VBox.setVgrow(spResumen, Priority.ALWAYS);

        seccionResumen.getChildren().addAll(titRes, spResumen);
        return seccionResumen;
    }

    private VBox crearTarjetaTamanoGrande(Producto p) {
        VBox card = new VBox(5);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(9, 7, 9, 7));
        card.setMinWidth(136);
        card.setPrefWidth(136);
        card.setMaxWidth(136);

        String etiquetaTamano = p.getTamano().isEmpty() ? "Estándar" : p.getTamano();

        Label lblTag = new Label(etiquetaTamano.toUpperCase());
        lblTag.setStyle("-fx-background-color: #EEF2FF; -fx-text-fill: #3730A3; -fx-padding: 2 9; -fx-background-radius: 10; -fx-font-size: 11px; -fx-font-weight: bold;");

        Label lblBadge = new Label();
        lblBadge.setStyle("-fx-background-color: #111111; -fx-text-fill: #FFFFFF; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-background-radius: 10; -fx-padding: 1 6;");
        lblBadge.setVisible(false);
        lblBadge.setManaged(false);

        ImageView img = new ImageView(UtilidadesImagen.obtenerImagenOptimizada(p.getImagenURL()));
        img.setFitHeight(62);
        img.setFitWidth(62);
        img.setPreserveRatio(true);

        StackPane imgWrap = new StackPane(img, lblBadge);
        StackPane.setAlignment(lblBadge, Pos.TOP_RIGHT);

        Label lblPrecio = new Label("Bs. " + String.format("%.2f", p.getPrecio()));
        lblPrecio.setStyle("-fx-font-size: 15.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");

        HBox filaBottom = new HBox(4);
        filaBottom.setAlignment(Pos.CENTER);

        Label lblStock = new Label();

        Button btnRestarRapido = new Button("−");
        btnRestarRapido.setMinSize(22, 22);
        btnRestarRapido.setPrefSize(22, 22);
        btnRestarRapido.setTooltip(new Tooltip("Quitar 1 unidad de este tamaño del carrito"));
        btnRestarRapido.setStyle("-fx-background-color: #FFEBEE; -fx-border-color: #EF9A9A; -fx-border-radius: 6; -fx-background-radius: 6; -fx-text-fill: #C62828; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 0; -fx-cursor: hand;");
        btnRestarRapido.setVisible(false);
        btnRestarRapido.setManaged(false);
        btnRestarRapido.setOnAction(e -> {
            e.consume();
            reducirUnaUnidadDeTamano(p);
        });

        Button btnRapido = new Button("⚡+1");
        btnRapido.setMinWidth(Region.USE_PREF_SIZE);
        btnRapido.setTooltip(new Tooltip("Agregar 1 unidad sin extras al instante"));
        btnRapido.setStyle("-fx-background-color: #E8F5E9; -fx-border-color: #A5D6A7; -fx-border-radius: 6; -fx-background-radius: 6; -fx-text-fill: #1B5E20; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-padding: 2 6; -fx-cursor: hand;");
        btnRapido.setOnAction(e -> {
            e.consume();
            seleccionarTamano(p);
            agregarUnidadYSeguir(p, false);
        });

        filaBottom.getChildren().addAll(lblStock, btnRestarRapido, btnRapido);
        card.getChildren().addAll(lblTag, imgWrap, lblPrecio, filaBottom);

        card.setOnMouseClicked(e -> {
            if (card.isDisabled()) return;
            if (e.getTarget() instanceof Node n && (esDescendienteDe(n, btnRapido) || esDescendienteDe(n, btnRestarRapido))) {
                return;
            }
            seleccionarTamano(p);
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() >= 2 && e.getClickCount() % 2 == 0) {
                agregarUnidadYSeguir(p, true);
            }
        });

        tarjetasTamano.put(p, card);
        labelsStockTamano.put(p, lblStock);
        badgesTamano.put(p, lblBadge);
        botonesRapidoTamano.put(p, btnRapido);
        botonesRestarTamano.put(p, btnRestarRapido);
        return card;
    }

    private void reducirUnaUnidadDeTamano(Producto p) {
        if (p == null || accionesCarrito == null || lineasEnCarrito.isEmpty()) return;

        DetalleFactura candidato = null;
        for (DetalleFactura df : lineasEnCarrito) {
            if (df.getProducto() != null && df.getProducto().getId() == p.getId()) {
                if (!df.tieneExtras()) {
                    candidato = df;
                    break;
                }
                candidato = df;
            }
        }
        if (candidato == null) return;

        accionesCarrito.reducir(candidato);
        String tag = p.isPromocion() ? "Combo" : (p.getTamano().isEmpty() ? p.getNombre() : p.getTamano());
        sincronizarTodoTrasCambioCarrito("-1 " + tag, false);
    }

    private void sincronizarTodoTrasCambioCarrito(String mensajePill, boolean esIncremento) {
        recargarStockDesdeCarrito();
        ajustarExtrasPorStock();
        if (modoPromocion) {
            refrescarEstadoPromocionEnVivo();
        } else {
            refrescarTarjetasTamanoEnVivo();
        }
        renderizarListaExtrasCompacta();
        renderizarResumenYCarrito();
        actualizarBotonToggleExtras();
        actualizarResumenPrecio();
        actualizarContadorEnOrden(mensajePill, esIncremento);
    }

    private VBox construirFooterIzquierdo() {
        VBox footer = new VBox(8);
        footer.setPadding(new Insets(10, 16, 14, 16));
        footer.setStyle("-fx-background-color: #FDF6E3; -fx-background-radius: 0 0 14 14; -fx-border-color: #E8DEC0; -fx-border-width: 1 0 0 0;");

        if (soloExtras && modoPromocion && cantidadLineaOriginal > 1) {
            chkSoloUnaUnidad = new CheckBox("Aplicar solo a 1 combo (separar de los " + cantidadLineaOriginal + " en carrito)");
            chkSoloUnaUnidad.setWrapText(true);
            chkSoloUnaUnidad.setSelected(true);
            chkSoloUnaUnidad.setStyle("-fx-font-size: 11.5px;");
            chkSoloUnaUnidad.selectedProperty().addListener((obs, oldV, newV) -> {
                aplicarSoloAUna = newV;
                ajustarExtrasPorStock();
                actualizarBordesYBadgesComponentes();
                renderizarListaExtrasCompacta();
                renderizarResumenYCarrito();
                actualizarResumenPrecio();
            });
            footer.getChildren().add(chkSoloUnaUnidad);
        }

        HBox filaTot = new HBox(8);
        filaTot.setAlignment(Pos.CENTER_LEFT);

        lblDesglosePrecio = new Label();
        lblDesglosePrecio.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #666666;");

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        lblTotalModal = new Label();
        lblTotalModal.setMinWidth(Region.USE_PREF_SIZE);
        lblTotalModal.setStyle("-fx-font-size: 17.5px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");

        filaTot.getChildren().addAll(lblDesglosePrecio, sp, lblTotalModal);

        HBox filaBtns = new HBox(10);
        filaBtns.setAlignment(Pos.CENTER_RIGHT);

        btnCerrarListo = new Button(soloExtras ? "Cancelar" : "Cerrar");
        btnCerrarListo.setMinWidth(Region.USE_PREF_SIZE);
        btnCerrarListo.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #CCCCCC; -fx-border-radius: 8; -fx-background-radius: 8; -fx-text-fill: #444444; -fx-font-weight: bold; -fx-font-size: 12.5px; -fx-padding: 9 16; -fx-cursor: hand;");
        btnCerrarListo.setOnAction(e -> stage.close());

        btnAccionPrincipal = new Button(soloExtras ? "💾 Aplicar Extras" : (modoPromocion ? "➕ Agregar combo" : "➕ Agregar al carrito"));
        btnAccionPrincipal.setMaxWidth(Double.MAX_VALUE);
        btnAccionPrincipal.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(btnAccionPrincipal, Priority.ALWAYS);
        btnAccionPrincipal.setStyle("-fx-background-color: linear-gradient(to right, #00ff88, #00cc6a); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-font-size: 13px; -fx-background-radius: 8; -fx-padding: 9 16; -fx-cursor: hand;");
        btnAccionPrincipal.setOnAction(e -> {
            if (soloExtras) {
                confirmarSoloExtrasYCerrar();
            } else {
                agregarUnidadYSeguir(productoSeleccionado, true);
            }
        });

        filaBtns.getChildren().addAll(btnCerrarListo, btnAccionPrincipal);
        footer.getChildren().addAll(filaTot, filaBtns);
        return footer;
    }

    // =========================================================================
    // PANEL DERECHO DESPLEGABLE DE EXTRAS (Vertical y compacto)
    // =========================================================================
    private VBox construirPanelDerechoExtras() {
        VBox panel = new VBox(6);
        panel.setMinWidth(ANCHO_PANEL_EXTRAS);
        panel.setPrefWidth(ANCHO_PANEL_EXTRAS);
        panel.setMaxWidth(ANCHO_PANEL_EXTRAS);
        panel.setPadding(new Insets(10, 12, 12, 12));
        panel.setStyle("-fx-background-color: #FAF8F2; -fx-background-radius: 0 0 14 0; -fx-border-color: #E8DEC0; -fx-border-width: 0 0 0 1.5;");

        HBox cabeceraEx = new HBox(6);
        cabeceraEx.setAlignment(Pos.CENTER_LEFT);
        Label lblTitEx = new Label("✨ EXTRAS");
        lblTitEx.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #8A6400;");
        Label lblHintEx = new Label("Clic +1 • Der. −1");
        lblHintEx.setStyle("-fx-font-size: 10px; -fx-text-fill: #888888;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        cabeceraEx.getChildren().addAll(lblTitEx, lblHintEx, sp);

        if (!soloExtras) {
            Button btnOcultar = new Button("◂");
            btnOcultar.setTooltip(new Tooltip("Ocultar panel de extras"));
            btnOcultar.setStyle("-fx-background-color: #EFECE2; -fx-text-fill: #555555; -fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 2 7; -fx-cursor: hand;");
            btnOcultar.setOnAction(e -> alternarPanelExtrasDerecho());
            cabeceraEx.getChildren().add(btnOcultar);
        }

        lblComponenteEnPanelExtras = new Label();
        lblComponenteEnPanelExtras.setMaxWidth(Double.MAX_VALUE);
        lblComponenteEnPanelExtras.setWrapText(true);
        lblComponenteEnPanelExtras.setStyle("-fx-background-color: #FFF3CD; -fx-border-color: #DAA520; -fx-border-radius: 7; -fx-background-radius: 7; -fx-padding: 4 8; -fx-text-fill: #5D4037; -fx-font-size: 11px; -fx-font-weight: bold;");
        lblComponenteEnPanelExtras.setVisible(false);
        lblComponenteEnPanelExtras.setManaged(false);

        VBox cuerpoExtras = construirControlesListaExtras();
        VBox.setVgrow(cuerpoExtras, Priority.ALWAYS);

        panel.getChildren().addAll(cabeceraEx, lblComponenteEnPanelExtras, cuerpoExtras);
        return panel;
    }

    // =========================================================================
    // MODO SOLO EXTRAS (producto individual desde el carrito)
    // =========================================================================
    private VBox construirVistaSoloExtras() {
        VBox cont = new VBox(0);

        VBox top = new VBox(2);
        top.setPadding(new Insets(12, 16, 6, 16));
        Label lblNom = new Label(nombreTitulo);
        lblNom.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #111111;");
        lblNom.setWrapText(true);
        Label lblHint = new Label("Clic en un extra para sumar (+1) • Clic derecho o [−] para restar");
        lblHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #777777;");
        top.getChildren().addAll(lblNom, lblHint);

        VBox cuerpoExtras = construirControlesListaExtras();
        cuerpoExtras.setPadding(new Insets(4, 16, 10, 16));
        VBox.setVgrow(cuerpoExtras, Priority.ALWAYS);

        VBox footer = new VBox(8);
        footer.setPadding(new Insets(10, 16, 14, 16));
        footer.setStyle("-fx-background-color: #FDF6E3; -fx-background-radius: 0 0 14 14; -fx-border-color: #E8DEC0; -fx-border-width: 1 0 0 0;");

        if (cantidadLineaOriginal > 1) {
            chkSoloUnaUnidad = new CheckBox("Aplicar solo a 1 unidad (separar de las " + cantidadLineaOriginal + " en carrito)");
            chkSoloUnaUnidad.setWrapText(true);
            chkSoloUnaUnidad.setSelected(true);
            chkSoloUnaUnidad.setStyle("-fx-font-size: 11.5px;");
            chkSoloUnaUnidad.selectedProperty().addListener((obs, oldV, newV) -> {
                aplicarSoloAUna = newV;
                ajustarExtrasPorStock();
                renderizarListaExtrasCompacta();
                actualizarResumenPrecio();
            });
            footer.getChildren().add(chkSoloUnaUnidad);
        }

        HBox filaTot = new HBox(8);
        filaTot.setAlignment(Pos.CENTER_LEFT);
        lblDesglosePrecio = new Label();
        lblDesglosePrecio.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        lblTotalModal = new Label();
        lblTotalModal.setMinWidth(Region.USE_PREF_SIZE);
        lblTotalModal.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");
        filaTot.getChildren().addAll(lblDesglosePrecio, sp, lblTotalModal);

        HBox filaBtns = new HBox(10);
        filaBtns.setAlignment(Pos.CENTER_RIGHT);

        btnCerrarListo = new Button("Cancelar");
        btnCerrarListo.setMinWidth(Region.USE_PREF_SIZE);
        btnCerrarListo.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #CCCCCC; -fx-border-radius: 8; -fx-background-radius: 8; -fx-text-fill: #444444; -fx-font-weight: bold; -fx-font-size: 12.5px; -fx-padding: 8 15; -fx-cursor: hand;");
        btnCerrarListo.setOnAction(e -> stage.close());

        btnAccionPrincipal = new Button("💾 Aplicar Extras");
        btnAccionPrincipal.setMinWidth(Region.USE_PREF_SIZE);
        btnAccionPrincipal.setStyle("-fx-background-color: linear-gradient(to right, #00ff88, #00cc6a); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-font-size: 12.5px; -fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand;");
        btnAccionPrincipal.setOnAction(e -> confirmarSoloExtrasYCerrar());

        filaBtns.getChildren().addAll(btnCerrarListo, btnAccionPrincipal);
        footer.getChildren().addAll(filaTot, filaBtns);

        cont.getChildren().addAll(top, cuerpoExtras, footer);
        return cont;
    }

    private VBox construirControlesListaExtras() {
        VBox box = new VBox(6);

        txtBuscarExtra = new TextField();
        txtBuscarExtra.setPromptText("🔍 Buscar extra...");
        txtBuscarExtra.setStyle("-fx-background-color: #FFFFFF; -fx-text-fill: #111111; -fx-border-color: #DDD7C5; -fx-border-radius: 7; -fx-background-radius: 7; -fx-padding: 5 9; -fx-font-size: 11.5px;");
        txtBuscarExtra.textProperty().addListener((obs, oldV, newV) -> renderizarListaExtrasCompacta());

        hboxCategoriasExtras = new HBox(5);
        hboxCategoriasExtras.setAlignment(Pos.CENTER_LEFT);
        hboxCategoriasExtras.setPadding(new Insets(1, 1, 2, 1));

        spCategoriasExtras = new ScrollPane(hboxCategoriasExtras);
        spCategoriasExtras.setFitToHeight(true);
        spCategoriasExtras.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        spCategoriasExtras.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        spCategoriasExtras.setMinHeight(31);
        spCategoriasExtras.setPrefHeight(32);
        spCategoriasExtras.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        configurarScrollHorizontalConRueda(spCategoriasExtras, hboxCategoriasExtras);

        cargarCategoriasExtras();

        vboxListaExtras = new VBox(4);
        vboxListaExtras.setPadding(new Insets(2, 2, 4, 2));

        ScrollPane scrollLista = new ScrollPane(vboxListaExtras);
        scrollLista.setFitToWidth(true);
        scrollLista.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollLista.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scrollLista, Priority.ALWAYS);

        box.getChildren().addAll(txtBuscarExtra, spCategoriasExtras, scrollLista);
        return box;
    }

    private void alternarPanelExtrasDerecho() {
        if (soloExtras || panelDerechoExtras == null || root == null) return;
        extrasDesplegado = !extrasDesplegado;

        panelDerechoExtras.setVisible(extrasDesplegado);
        panelDerechoExtras.setManaged(extrasDesplegado);

        double nuevoAncho = extrasDesplegado
                ? (ANCHO_PANEL_IZQUIERDO + ANCHO_PANEL_EXTRAS)
                : ANCHO_PANEL_IZQUIERDO;

        root.setMinWidth(nuevoAncho);
        root.setPrefWidth(nuevoAncho);
        root.setMaxWidth(nuevoAncho);

        actualizarBotonToggleExtras();
        if (extrasDesplegado) {
            actualizarEtiquetaComponenteEnPanelExtras();
            renderizarListaExtrasCompacta();
        }

        Platform.runLater(() -> {
            if (stage != null) {
                stage.sizeToScene();
                mantenerVentanaDentroDePantalla();
            }
        });
    }

    private void mantenerVentanaDentroDePantalla() {
        if (stage == null) return;
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        if (stage.getX() + stage.getWidth() > bounds.getMaxX() - 10) {
            stage.setX(Math.max(bounds.getMinX() + 10, bounds.getMaxX() - stage.getWidth() - 14));
        }
    }

    private int contarExtrasEnMapa(Map<String, Integer> mapa) {
        if (mapa == null || mapa.isEmpty()) return 0;
        int sum = 0;
        for (Integer v : mapa.values()) {
            if (v != null && v > 0) sum += v;
        }
        return sum;
    }

    private int contarTotalExtrasSeleccionados() {
        if (!modoPromocion) {
            return contarExtrasEnMapa(extrasElegidos);
        }
        int total = 0;
        for (Map<String, Integer> mapa : extrasPorComponente.values()) {
            total += contarExtrasEnMapa(mapa);
        }
        return total;
    }

    private void limpiarTodosLosExtrasActuales() {
        if (modoPromocion) {
            for (Map<String, Integer> mapa : extrasPorComponente.values()) {
                mapa.clear();
            }
        } else {
            extrasElegidos.clear();
        }
    }

    private Map<String, Integer> obtenerMapaExtrasActivo() {
        if (!modoPromocion) {
            return extrasElegidos;
        }
        if (componenteActivo == null) {
            return Collections.emptyMap();
        }
        return extrasPorComponente.computeIfAbsent(componenteActivo.indice, k -> new LinkedHashMap<>());
    }

    private void actualizarBotonToggleExtras() {
        if (btnToggleExtras == null) return;
        int totalExtras = contarTotalExtrasSeleccionados();
        String sufijoCant = totalExtras > 0 ? (" (" + totalExtras + ")") : "";

        if (extrasDesplegado) {
            btnToggleExtras.setText("✨ Extras" + sufijoCant + " ◂");
            btnToggleExtras.setStyle("-fx-background-color: #111111; -fx-text-fill: #FFC107; -fx-font-weight: bold; -fx-font-size: 12px; -fx-background-radius: 9; -fx-padding: 6 12; -fx-cursor: hand;");
        } else {
            btnToggleExtras.setText("✨ Extras" + sufijoCant + " ▸");
            btnToggleExtras.setStyle(totalExtras > 0
                    ? "-fx-background-color: linear-gradient(to right, #FFC107, #DAA520); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-font-size: 12px; -fx-background-radius: 9; -fx-padding: 6 12; -fx-cursor: hand;"
                    : "-fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-radius: 9; -fx-background-radius: 9; -fx-text-fill: #7A5C00; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 6 12; -fx-cursor: hand;");
        }
    }

    private void renderizarResumenYCarrito() {
        if (vboxResumenUnidad == null) return;
        vboxResumenUnidad.getChildren().clear();

        boolean hayExtras = contarTotalExtrasSeleccionados() > 0;
        if (btnLimpiarExtrasResumen != null) {
            btnLimpiarExtrasResumen.setVisible(hayExtras);
            btnLimpiarExtrasResumen.setManaged(hayExtras);
        }

        // --- BLOQUE 1: Unidad / Combo que se está configurando ahora ---
        if (modoPromocion && promocionObjetivo != null) {
            HBox filaBase = new HBox(6);
            filaBase.setAlignment(Pos.CENTER_LEFT);
            Label lblBase = new Label("• " + promocionObjetivo.getNombre());
            lblBase.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");
            Region spBase = new Region();
            HBox.setHgrow(spBase, Priority.ALWAYS);
            Label lblPrecioBase = new Label("Bs. " + String.format("%.2f", promocionObjetivo.getPrecio()));
            lblPrecioBase.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");
            filaBase.getChildren().addAll(lblBase, spBase, lblPrecioBase);
            vboxResumenUnidad.getChildren().add(filaBase);

            if (!hayExtras) {
                Label lblSinEx = new Label("  Sin extras — selecciona un producto arriba y agrega extras");
                lblSinEx.setStyle("-fx-font-size: 11px; -fx-text-fill: #888888; -fx-padding: 1 0 2 0;");
                lblSinEx.setWrapText(true);
                vboxResumenUnidad.getChildren().add(lblSinEx);
            } else {
                for (ComponenteCombo comp : componentesCombo) {
                    Map<String, Integer> mapComp = extrasPorComponente.get(comp.indice);
                    if (mapComp == null || mapComp.isEmpty()) continue;

                    Label lblCompTit = new Label("  ▸ " + comp.etiqueta + ":");
                    lblCompTit.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #3730A3; -fx-padding: 2 0 0 0;");
                    vboxResumenUnidad.getChildren().add(lblCompTit);

                    for (Map.Entry<String, Integer> entry : new ArrayList<>(mapComp.entrySet())) {
                        Insumo ins = inventario.get(entry.getKey());
                        int cant = entry.getValue();
                        if (ins == null || cant <= 0) continue;

                        HBox filaEx = new HBox(6);
                        filaEx.setAlignment(Pos.CENTER_LEFT);

                        String cantPref = cant > 1 ? (cant + "x ") : "";
                        Label lblNomEx = new Label("      + " + cantPref + ins.getNombre());
                        lblNomEx.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #7A5C00;");

                        Button btnQuitarEx = new Button("✕");
                        btnQuitarEx.setStyle("-fx-background-color: transparent; -fx-text-fill: #C62828; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 0 4; -fx-cursor: hand;");
                        final int compIdx = comp.indice;
                        final String codRemove = entry.getKey();
                        btnQuitarEx.setOnAction(e -> {
                            Map<String, Integer> m = extrasPorComponente.get(compIdx);
                            if (m != null) m.remove(codRemove);
                            actualizarBordesYBadgesComponentes();
                            renderizarListaExtrasCompacta();
                            renderizarResumenYCarrito();
                            actualizarBotonToggleExtras();
                            actualizarResumenPrecio();
                        });

                        Region spEx = new Region();
                        HBox.setHgrow(spEx, Priority.ALWAYS);

                        Label lblPrecioEx = new Label("+Bs. " + String.format("%.2f", ins.getPrecioExtra() * cant));
                        lblPrecioEx.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");

                        filaEx.getChildren().addAll(lblNomEx, btnQuitarEx, spEx, lblPrecioEx);
                        vboxResumenUnidad.getChildren().add(filaEx);
                    }
                }
            }
        } else if (productoSeleccionado == null) {
            Label lblSin = new Label("No hay tamaños disponibles con stock.");
            lblSin.setStyle("-fx-font-size: 12px; -fx-text-fill: #D32F2F; -fx-font-weight: bold;");
            vboxResumenUnidad.getChildren().add(lblSin);
        } else {
            HBox filaBase = new HBox(6);
            filaBase.setAlignment(Pos.CENTER_LEFT);
            String tamStr = productoSeleccionado.getTamano().isEmpty() ? productoSeleccionado.getNombre() : productoSeleccionado.getTamano();
            Label lblBase = new Label("• " + tamStr);
            lblBase.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");
            Region spBase = new Region();
            HBox.setHgrow(spBase, Priority.ALWAYS);
            Label lblPrecioBase = new Label("Bs. " + String.format("%.2f", productoSeleccionado.getPrecio()));
            lblPrecioBase.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");
            filaBase.getChildren().addAll(lblBase, spBase, lblPrecioBase);
            vboxResumenUnidad.getChildren().add(filaBase);

            if (extrasElegidos.isEmpty()) {
                Label lblSinEx = new Label("  Sin extras — pulsa \"✨ Extras ▸\" si desea agregar");
                lblSinEx.setStyle("-fx-font-size: 11px; -fx-text-fill: #888888; -fx-padding: 1 0 2 0;");
                vboxResumenUnidad.getChildren().add(lblSinEx);
            } else {
                for (Map.Entry<String, Integer> entry : new ArrayList<>(extrasElegidos.entrySet())) {
                    Insumo ins = inventario.get(entry.getKey());
                    int cant = entry.getValue();
                    if (ins == null || cant <= 0) continue;

                    HBox filaEx = new HBox(6);
                    filaEx.setAlignment(Pos.CENTER_LEFT);

                    String cantPref = cant > 1 ? (cant + "x ") : "";
                    Label lblNomEx = new Label("  + " + cantPref + ins.getNombre());
                    lblNomEx.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #7A5C00;");

                    Button btnQuitarEx = new Button("✕");
                    btnQuitarEx.setStyle("-fx-background-color: transparent; -fx-text-fill: #C62828; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 0 4; -fx-cursor: hand;");
                    btnQuitarEx.setOnAction(e -> {
                        extrasElegidos.remove(entry.getKey());
                        renderizarListaExtrasCompacta();
                        renderizarResumenYCarrito();
                        actualizarBotonToggleExtras();
                        actualizarResumenPrecio();
                    });

                    Region spEx = new Region();
                    HBox.setHgrow(spEx, Priority.ALWAYS);

                    Label lblPrecioEx = new Label("+Bs. " + String.format("%.2f", ins.getPrecioExtra() * cant));
                    lblPrecioEx.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #218c4e;");

                    filaEx.getChildren().addAll(lblNomEx, btnQuitarEx, spEx, lblPrecioEx);
                    vboxResumenUnidad.getChildren().add(filaEx);
                }
            }
        }

        // --- BLOQUE 2: Líneas de este producto/promo ya agregadas en el carrito ---
        if (!soloExtras && !lineasEnCarrito.isEmpty() && accionesCarrito != null) {
            Separator sep = new Separator();
            sep.setPadding(new Insets(4, 0, 2, 0));

            int totalUnidades = lineasEnCarrito.stream().mapToInt(DetalleFactura::getCantidad).sum();
            Label lblEnCarrito = new Label("EN EL CARRITO (" + totalUnidades + ")");
            lblEnCarrito.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #1B5E20;");

            vboxResumenUnidad.getChildren().addAll(sep, lblEnCarrito);

            String estiloMiniBtn = "-fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 5; -fx-padding: 1 7; -fx-cursor: hand;";

            for (DetalleFactura df : lineasEnCarrito) {
                HBox filaLinea = new HBox(6);
                filaLinea.setAlignment(Pos.CENTER_LEFT);
                filaLinea.setPadding(new Insets(4, 7, 4, 7));
                filaLinea.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #E2E8F0; -fx-border-radius: 7; -fx-background-radius: 7;");

                VBox infoLinea = new VBox(1);
                infoLinea.setMinWidth(0);

                String nomLinea = df.getProducto().isPromocion()
                        ? df.getProducto().getNombre()
                        : (df.getProducto().getTamano().isEmpty() ? df.getProducto().getNombre() : df.getProducto().getTamano());

                Label lblTituloLinea = new Label(df.getCantidad() + "x " + nomLinea + "  •  Bs. " + String.format("%.2f", df.getSubtotal()));
                lblTituloLinea.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #111111;");
                infoLinea.getChildren().add(lblTituloLinea);

                if (df.tieneExtras()) {
                    StringBuilder sbEx = new StringBuilder();
                    for (int i = 0; i < df.getExtras().size(); i++) {
                        ExtraSeleccionado ex = df.getExtras().get(i);
                        if (i > 0) sbEx.append(", ");
                        sbEx.append("+");
                        if (ex.getCantidadExtra() > 1) sbEx.append(ex.getCantidadExtra()).append("x ");
                        sbEx.append(ex.getNombreInsumo());
                    }
                    Label lblSubEx = new Label(sbEx.toString());
                    lblSubEx.setStyle("-fx-font-size: 10px; -fx-text-fill: #8A6400; -fx-font-weight: bold;");
                    lblSubEx.setWrapText(true);
                    infoLinea.getChildren().add(lblSubEx);
                }

                HBox.setHgrow(infoLinea, Priority.ALWAYS);

                Button btnMenos = new Button("−");
                btnMenos.setMinWidth(24);
                btnMenos.setStyle(estiloMiniBtn + "-fx-background-color: #F3F4F6; -fx-text-fill: #111111;");
                btnMenos.setOnAction(e -> {
                    e.consume();
                    accionesCarrito.reducir(df);
                    sincronizarTodoTrasCambioCarrito("-1 " + nomLinea, false);
                });

                Button btnMas = new Button("+");
                btnMas.setMinWidth(24);
                btnMas.setStyle(estiloMiniBtn + "-fx-background-color: #E8F5E9; -fx-text-fill: #1B5E20;");
                btnMas.setOnAction(e -> {
                    e.consume();
                    accionesCarrito.incrementar(df);
                    sincronizarTodoTrasCambioCarrito("+1 " + nomLinea, true);
                });

                Button btnQuitar = new Button("🗑");
                btnQuitar.setMinWidth(24);
                btnQuitar.setStyle(estiloMiniBtn + "-fx-background-color: #FFEBEE; -fx-text-fill: #C62828;");
                btnQuitar.setOnAction(e -> {
                    e.consume();
                    accionesCarrito.quitar(df);
                    sincronizarTodoTrasCambioCarrito("Quitado", false);
                });

                filaLinea.getChildren().addAll(infoLinea, btnMenos, btnMas, btnQuitar);
                vboxResumenUnidad.getChildren().add(filaLinea);
            }
        }
    }

    private void renderizarListaExtrasCompacta() {
        if (vboxListaExtras == null) return;
        vboxListaExtras.getChildren().clear();

        if (modoPromocion && (componenteActivo == null || !componenteActivo.permiteExtras)) {
            Label lblSel = new Label("Seleccione un producto preparable del combo\npara asignarle extras.");
            lblSel.setTextAlignment(TextAlignment.CENTER);
            lblSel.setMaxWidth(Double.MAX_VALUE);
            lblSel.setStyle("-fx-text-fill: #888888; -fx-font-size: 11.5px; -fx-padding: 24 6;");
            vboxListaExtras.getChildren().add(lblSel);
            return;
        }

        String filtro = (txtBuscarExtra != null && txtBuscarExtra.getText() != null)
                ? txtBuscarExtra.getText().trim().toLowerCase()
                : "";

        List<Insumo> extrasDisponibles = inventario.values().stream()
                .filter(ins -> ins != null && ins.isEsExtra() && ins.getCantidadExtra() > 0)
                .filter(ins -> "Todos".equalsIgnoreCase(categoriaExtraActiva)
                        || obtenerCategoriaNormalizadaExtra(ins).equalsIgnoreCase(categoriaExtraActiva))
                .filter(ins -> filtro.isEmpty() || ins.getNombre().toLowerCase().contains(filtro))
                .sorted(Comparator.comparing(Insumo::getNombre, String.CASE_INSENSITIVE_ORDER))
                .toList();

        if (extrasDisponibles.isEmpty()) {
            Label lblVacio = new Label(filtro.isEmpty() && "Todos".equals(categoriaExtraActiva)
                    ? "No hay insumos marcados como extras.\nActívalos desde Inventario."
                    : "Sin extras en esta categoría o búsqueda.");
            lblVacio.setTextAlignment(TextAlignment.CENTER);
            lblVacio.setMaxWidth(Double.MAX_VALUE);
            lblVacio.setStyle("-fx-text-fill: #888888; -fx-font-size: 11.5px; -fx-padding: 24 6;");
            vboxListaExtras.getChildren().add(lblVacio);
            return;
        }

        Map<String, Integer> mapaActivo = obtenerMapaExtrasActivo();

        for (Insumo ins : extrasDisponibles) {
            int maxPorciones = calcularMaxPorcionesExtra(ins);
            int actual = mapaActivo.getOrDefault(ins.getCodigo(), 0);
            if (actual > maxPorciones) {
                actual = maxPorciones;
                if (actual <= 0) mapaActivo.remove(ins.getCodigo());
                else mapaActivo.put(ins.getCodigo(), actual);
            }
            boolean sinStock = maxPorciones <= 0;
            boolean elegido = actual > 0;

            HBox fila = new HBox(6);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.setPadding(new Insets(5, 8, 5, 8));
            fila.setStyle(elegido
                    ? "-fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-width: 1.5; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;"
                    : "-fx-background-color: #FFFFFF; -fx-border-color: #E6E2D5; -fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;");
            if (sinStock) fila.setOpacity(0.48);

            VBox textos = new VBox(1);
            textos.setMinWidth(0);

            Label lblNom = new Label(ins.getNombre());
            lblNom.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #111111;");
            lblNom.setWrapText(true);

            String uni = ins.getUnidad() != null ? ins.getUnidad().trim() : "";
            String cantFmt = (ins.getCantidadExtra() == Math.floor(ins.getCantidadExtra()))
                    ? String.valueOf((long) ins.getCantidadExtra())
                    : String.valueOf(ins.getCantidadExtra());
            String stockTxt = sinStock ? (ins.isVencido() ? "VENCIDO" : "AGOTADO") : ("Disp:" + maxPorciones);

            Label lblMeta = new Label("+Bs." + String.format("%.2f", ins.getPrecioExtra()) + " • " + cantFmt + uni + " • " + stockTxt);
            lblMeta.setStyle(sinStock
                    ? "-fx-font-size: 9.8px; -fx-text-fill: #D32F2F; -fx-font-weight: bold;"
                    : "-fx-font-size: 9.8px; -fx-text-fill: #666666;");

            textos.getChildren().addAll(lblNom, lblMeta);
            HBox.setHgrow(textos, Priority.ALWAYS);
            fila.getChildren().add(textos);

            final int cantActual = actual;
            Button btnMenos = null;

            if (elegido) {
                btnMenos = new Button("−");
                btnMenos.setMinSize(22, 22);
                btnMenos.setPrefSize(22, 22);
                btnMenos.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #D5C493; -fx-border-radius: 6; -fx-background-radius: 6; -fx-text-fill: #333333; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 0; -fx-cursor: hand;");
                btnMenos.setOnAction(e -> {
                    e.consume();
                    modificarExtra(ins.getCodigo(), cantActual - 1, maxPorciones);
                });

                Label lblCant = new Label("x" + actual);
                lblCant.setMinWidth(Region.USE_PREF_SIZE);
                lblCant.setStyle("-fx-background-color: #DAA520; -fx-text-fill: #FFFFFF; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-background-radius: 9; -fx-padding: 1 6;");

                fila.getChildren().addAll(btnMenos, lblCant);
            } else if (!sinStock) {
                Label lblPlusHint = new Label("+");
                lblPlusHint.setMinWidth(18);
                lblPlusHint.setAlignment(Pos.CENTER);
                lblPlusHint.setStyle("-fx-text-fill: #218c4e; -fx-font-size: 13px; -fx-font-weight: bold;");
                fila.getChildren().add(lblPlusHint);
            }

            final Button refMenos = btnMenos;
            fila.setOnMouseClicked(e -> {
                if (sinStock) return;
                if (refMenos != null && e.getTarget() instanceof Node n && esDescendienteDe(n, refMenos)) return;

                if (e.getButton() == MouseButton.SECONDARY) {
                    if (cantActual > 0) modificarExtra(ins.getCodigo(), cantActual - 1, maxPorciones);
                } else if (e.getButton() == MouseButton.PRIMARY) {
                    if (cantActual < maxPorciones) {
                        modificarExtra(ins.getCodigo(), cantActual + 1, maxPorciones);
                    }
                }
            });

            vboxListaExtras.getChildren().add(fila);
        }
    }

    private void modificarExtra(String codigoInsumo, int nuevaCant, int maxPorciones) {
        Map<String, Integer> mapaActivo = obtenerMapaExtrasActivo();
        if (nuevaCant <= 0) {
            mapaActivo.remove(codigoInsumo);
        } else {
            mapaActivo.put(codigoInsumo, Math.min(nuevaCant, maxPorciones));
        }
        if (modoPromocion) {
            actualizarBordesYBadgesComponentes();
        }
        renderizarListaExtrasCompacta();
        renderizarResumenYCarrito();
        actualizarBotonToggleExtras();
        actualizarResumenPrecio();
    }

    private void configurarScrollHorizontalConRueda(ScrollPane sp, Region contenido) {
        sp.setOnScroll(ev -> {
            if (ev.getDeltaY() != 0) {
                double anchoCont = contenido.getBoundsInLocal().getWidth();
                double anchoVista = sp.getViewportBounds().getWidth();
                if (anchoCont > anchoVista) {
                    double paso = (-ev.getDeltaY() / (anchoCont - anchoVista)) * 1.5;
                    sp.setHvalue(Math.max(0, Math.min(1, sp.getHvalue() + paso)));
                    ev.consume();
                }
            }
        });
    }

    private boolean esDescendienteDe(Node nodo, Node posiblePadre) {
        for (Node cur = nodo; cur != null; cur = cur.getParent()) {
            if (cur == posiblePadre) return true;
        }
        return false;
    }

    private void refrescarTarjetasTamanoEnVivo() {
        for (Producto p : variantes) {
            VBox card = tarjetasTamano.get(p);
            Label lblStock = labelsStockTamano.get(p);
            Label lblBadge = badgesTamano.get(p);
            Button btnRapido = botonesRapidoTamano.get(p);
            Button btnRestar = botonesRestarTamano.get(p);
            if (card == null || lblStock == null) continue;

            int stockDisp = calcularDisponibilidadProducto(p);
            boolean disponible = stockDisp > 0;
            int enOrden = enCarritoPorProducto.getOrDefault(p.getId(), 0);
            boolean mostrarRestar = enOrden > 0 && accionesCarrito != null;

            lblStock.setText(disponible
                    ? (mostrarRestar ? ("D:" + stockDisp) : ("Disp: " + stockDisp))
                    : "AGOTADO");
            lblStock.setStyle(disponible
                    ? "-fx-text-fill: #218c4e; -fx-font-weight: bold; -fx-font-size: 10.5px;"
                    : "-fx-text-fill: #ff4c4c; -fx-font-weight: bold; -fx-font-size: 10.5px;");

            card.setDisable(!disponible && !mostrarRestar);
            card.setOpacity((disponible || mostrarRestar) ? 1.0 : 0.45);
            if (btnRapido != null) btnRapido.setDisable(!disponible);

            if (btnRestar != null) {
                btnRestar.setVisible(mostrarRestar);
                btnRestar.setManaged(mostrarRestar);
            }

            if (lblBadge != null) {
                lblBadge.setVisible(enOrden > 0);
                lblBadge.setManaged(enOrden > 0);
                if (enOrden > 0) lblBadge.setText(String.valueOf(enOrden));
            }
        }

        if (productoSeleccionado != null && calcularDisponibilidadProducto(productoSeleccionado) <= 0) {
            preseleccionarPrimerTamanoDisponible();
        }
        actualizarBordeSeleccionTamano();
    }

    private void actualizarContadorEnOrden(String mensajeBreve, boolean esIncremento) {
        if (lblEstadoCarrito == null) return;
        int totalEnOrden = 0;
        for (Producto v : variantes) {
            totalEnOrden += enCarritoPorProducto.getOrDefault(v.getId(), 0);
        }

        if (animacionEstado != null) animacionEstado.stop();

        if (mensajeBreve != null) {
            String pref = esIncremento ? "✅ " : "➖ ";
            String bg = esIncremento ? "#218c4e" : "#B71C1C";
            lblEstadoCarrito.setText(pref + mensajeBreve);
            lblEstadoCarrito.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: #FFFFFF; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3 9; -fx-background-radius: 12;");
            final int totalSnap = totalEnOrden;
            animacionEstado = new PauseTransition(Duration.seconds(1.5));
            animacionEstado.setOnFinished(ev -> mostrarPillNormalOrden(totalSnap));
            animacionEstado.play();
        } else {
            mostrarPillNormalOrden(totalEnOrden);
        }
    }

    private void mostrarPillNormalOrden(int totalEnOrden) {
        if (lblEstadoCarrito == null) return;
        if (totalEnOrden > 0) {
            lblEstadoCarrito.setText("🛒 " + totalEnOrden + " en orden");
            lblEstadoCarrito.setStyle("-fx-background-color: #E8F5E9; -fx-border-color: #A5D6A7; -fx-border-radius: 12; -fx-background-radius: 12; -fx-text-fill: #1B5E20; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3 9;");
        } else {
            lblEstadoCarrito.setText("🛒 0 en orden");
            lblEstadoCarrito.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #E0E0E0; -fx-border-radius: 12; -fx-background-radius: 12; -fx-text-fill: #666666; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3 9;");
        }
    }

    private void agregarUnidadYSeguir(Producto p, boolean incluirExtrasSeleccionados) {
        if (p == null || onAgregarDirecto == null) return;

        List<ExtraSeleccionado> extrasEnviar;
        if (incluirExtrasSeleccionados) {
            ajustarExtrasPorStock();
            extrasEnviar = construirListaExtrasSeleccionados();
        } else {
            extrasEnviar = Collections.emptyList();
        }

        boolean agregado = Boolean.TRUE.equals(onAgregarDirecto.apply(p, extrasEnviar));
        if (!agregado) return;

        if (btnCerrarListo != null) {
            btnCerrarListo.setText("✔ Listo / Cerrar");
            btnCerrarListo.setStyle("-fx-background-color: #111111; -fx-border-color: #111111; -fx-border-radius: 8; -fx-background-radius: 8; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12.5px; -fx-padding: 9 16; -fx-cursor: hand;");
        }

        if (incluirExtrasSeleccionados) {
            limpiarTodosLosExtrasActuales();
        }

        String tag = p.isPromocion() ? "Combo" : (p.getTamano().isEmpty() ? p.getNombre() : p.getTamano());
        String msg = "+1 " + tag + (extrasEnviar.isEmpty() ? "" : (" (+" + extrasEnviar.size() + " ext.)"));
        sincronizarTodoTrasCambioCarrito(msg, true);
    }

    private String obtenerCategoriaNormalizadaExtra(Insumo ins) {
        if (ins == null || ins.getCategoria() == null || ins.getCategoria().trim().isEmpty()) {
            return "Otros";
        }
        return ins.getCategoria().trim();
    }

    private void cargarCategoriasExtras() {
        Set<String> cats = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Insumo ins : inventario.values()) {
            if (ins != null && ins.isEsExtra() && ins.getCantidadExtra() > 0) {
                cats.add(obtenerCategoriaNormalizadaExtra(ins));
            }
        }

        categoriasExtrasDisponibles.clear();
        categoriasExtrasDisponibles.add("Todos");
        categoriasExtrasDisponibles.addAll(cats);

        if (!categoriasExtrasDisponibles.contains(categoriaExtraActiva)) {
            categoriaExtraActiva = "Todos";
        }

        hboxCategoriasExtras.getChildren().clear();
        botonesCategoriaExtra.clear();

        boolean mostrarBarra = categoriasExtrasDisponibles.size() > 2;
        spCategoriasExtras.setVisible(mostrarBarra);
        spCategoriasExtras.setManaged(mostrarBarra);

        for (String cat : categoriasExtrasDisponibles) {
            Button btn = new Button(cat);
            btn.setMinWidth(Region.USE_PREF_SIZE);
            aplicarEstiloChipCategoriaExtra(btn, cat.equals(categoriaExtraActiva));
            btn.setOnAction(e -> seleccionarCategoriaExtra(cat));
            botonesCategoriaExtra.put(cat, btn);
            hboxCategoriasExtras.getChildren().add(btn);
        }
    }

    private void aplicarEstiloChipCategoriaExtra(Button btn, boolean activo) {
        btn.setStyle(activo
                ? "-fx-background-color: linear-gradient(to right, #FFC107, #DAA520); -fx-text-fill: #111111; -fx-font-weight: bold; -fx-font-size: 10.5px; -fx-background-radius: 11; -fx-padding: 3 9; -fx-cursor: hand;"
                : "-fx-background-color: #ECEAE2; -fx-text-fill: #444444; -fx-font-weight: bold; -fx-font-size: 10.5px; -fx-background-radius: 11; -fx-padding: 3 9; -fx-cursor: hand;");
    }

    private void seleccionarCategoriaExtra(String cat) {
        if (cat.equals(categoriaExtraActiva)) return;

        Button anterior = botonesCategoriaExtra.get(categoriaExtraActiva);
        if (anterior != null) aplicarEstiloChipCategoriaExtra(anterior, false);

        categoriaExtraActiva = cat;
        Button nuevo = botonesCategoriaExtra.get(categoriaExtraActiva);
        if (nuevo != null) aplicarEstiloChipCategoriaExtra(nuevo, true);

        renderizarListaExtrasCompacta();
        centrarCategoriaExtraActiva();
    }

    private void centrarCategoriaExtraActiva() {
        if (spCategoriasExtras == null || !spCategoriasExtras.isVisible()) return;
        Platform.runLater(() -> {
            int idx = categoriasExtrasDisponibles.indexOf(categoriaExtraActiva);
            if (idx < 0 || idx >= hboxCategoriasExtras.getChildren().size()) return;

            hboxCategoriasExtras.applyCss();
            hboxCategoriasExtras.layout();

            double contenido = hboxCategoriasExtras.getBoundsInLocal().getWidth();
            double vista = spCategoriasExtras.getViewportBounds().getWidth();
            if (contenido <= vista) return;

            Node btn = hboxCategoriasExtras.getChildren().get(idx);
            double centroBoton = btn.getBoundsInParent().getMinX() + btn.getBoundsInParent().getWidth() / 2;
            double hvalue = (centroBoton - vista / 2) / (contenido - vista);
            spCategoriasExtras.setHvalue(Math.max(0, Math.min(1, hvalue)));
        });
    }

    private void preseleccionarPrimerTamanoDisponible() {
        for (Producto p : variantes) {
            if (calcularDisponibilidadProducto(p) > 0) {
                seleccionarTamano(p);
                return;
            }
        }
        productoSeleccionado = null;
        if (btnAccionPrincipal != null) btnAccionPrincipal.setDisable(true);
    }

    private void seleccionarTamano(Producto p) {
        boolean cambioDeTamano = (this.productoSeleccionado != null && p != null && this.productoSeleccionado.getId() != p.getId());
        this.productoSeleccionado = p;
        if (cambioDeTamano) {
            extrasElegidos.clear();
        }
        actualizarBordeSeleccionTamano();
        ajustarExtrasPorStock();
        renderizarListaExtrasCompacta();
        renderizarResumenYCarrito();
        actualizarBotonToggleExtras();
        actualizarResumenPrecio();
    }

    private void actualizarBordeSeleccionTamano() {
        for (Map.Entry<Producto, VBox> entry : tarjetasTamano.entrySet()) {
            VBox card = entry.getValue();
            boolean disponible = calcularDisponibilidadProducto(entry.getKey()) > 0;
            boolean seleccionado = (productoSeleccionado != null && entry.getKey().getId() == productoSeleccionado.getId() && disponible);
            if (seleccionado) {
                card.setStyle("-fx-background-color: #FFF8E1; -fx-border-color: #DAA520; -fx-border-width: 2.3; -fx-border-radius: 13; -fx-background-radius: 13; -fx-cursor: hand;");
            } else {
                card.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: #E0E0E0; -fx-border-width: 1.2; -fx-border-radius: 13; -fx-background-radius: 13; -fx-cursor: hand;");
            }
        }
    }

    private int unidadesAfectadasActuales() {
        if (!soloExtras) return 1;
        return (cantidadLineaOriginal > 1 && aplicarSoloAUna) ? 1 : cantidadLineaOriginal;
    }

    private double obtenerInsumoReservadoParaCalculoExtra(String codInsumo, int indiceComponenteOmitir) {
        double reservado = insumosReservadosBase.getOrDefault(codInsumo, 0.0);

        if (!soloExtras) {
            if (modoPromocion && promocionObjetivo != null && promocionObjetivo.getProductosCombo() != null) {
                for (DetalleCombo dc : promocionObjetivo.getProductosCombo()) {
                    if (dc != null && dc.getProducto() != null && dc.getProducto().tieneReceta() && dc.getProducto().getReceta() != null) {
                        reservado += dc.getProducto().getReceta().getIngredientes().getOrDefault(codInsumo, 0.0) * dc.getCantidad();
                    }
                }
            } else if (productoSeleccionado != null && productoSeleccionado.tieneReceta() && productoSeleccionado.getReceta() != null) {
                reservado += productoSeleccionado.getReceta().getIngredientes().getOrDefault(codInsumo, 0.0);
            }
        } else {
            int unidadesSinCambiar = cantidadLineaOriginal - unidadesAfectadasActuales();
            if (unidadesSinCambiar > 0) {
                for (ExtraSeleccionado exOld : extrasOriginales) {
                    if (codInsumo.equals(exOld.getCodigoInsumo())) {
                        reservado += exOld.getConsumoInsumoPorUnidad() * unidadesSinCambiar;
                    }
                }
            }
        }

        // En modo promoción, reservar también lo que ya está elegido en los OTROS componentes de este mismo combo
        if (modoPromocion) {
            Insumo ins = inventario.get(codInsumo);
            double cantPorcion = (ins != null) ? ins.getCantidadExtra() : 0.0;
            if (cantPorcion > 0) {
                for (Map.Entry<Integer, Map<String, Integer>> compEntry : extrasPorComponente.entrySet()) {
                    if (compEntry.getKey() == indiceComponenteOmitir) continue;
                    int cantOtro = compEntry.getValue().getOrDefault(codInsumo, 0);
                    if (cantOtro > 0) {
                        reservado += cantOtro * cantPorcion * unidadesAfectadasActuales();
                    }
                }
            }
        }

        return reservado;
    }

    private int calcularMaxPorcionesExtra(Insumo ins) {
        int idxComp = (modoPromocion && componenteActivo != null) ? componenteActivo.indice : -1;
        return calcularMaxPorcionesExtraParaComponente(ins, idxComp);
    }

    private int calcularMaxPorcionesExtraParaComponente(Insumo ins, int indiceComponente) {
        if (ins == null || ins.isVencido() || ins.getCantidadExtra() <= 0) return 0;
        double reservado = obtenerInsumoReservadoParaCalculoExtra(ins.getCodigo(), indiceComponente);
        double libre = Math.max(0.0, ins.getStockActual() - reservado);
        double consumoPorPaso = ins.getCantidadExtra() * unidadesAfectadasActuales();
        if (consumoPorPaso <= 0) return 0;
        return (int) Math.floor((libre / consumoPorPaso) + 0.0001);
    }

    private void ajustarExtrasPorStock() {
        if (!modoPromocion) {
            Iterator<Map.Entry<String, Integer>> it = extrasElegidos.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, Integer> entry = it.next();
                Insumo ins = inventario.get(entry.getKey());
                int max = calcularMaxPorcionesExtraParaComponente(ins, -1);
                if (max <= 0) {
                    it.remove();
                } else if (entry.getValue() > max) {
                    entry.setValue(max);
                }
            }
        } else {
            for (ComponenteCombo comp : componentesCombo) {
                Map<String, Integer> mapComp = extrasPorComponente.get(comp.indice);
                if (mapComp == null) continue;
                Iterator<Map.Entry<String, Integer>> it = mapComp.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<String, Integer> entry = it.next();
                    Insumo ins = inventario.get(entry.getKey());
                    int max = calcularMaxPorcionesExtraParaComponente(ins, comp.indice);
                    if (max <= 0) {
                        it.remove();
                    } else if (entry.getValue() > max) {
                        entry.setValue(max);
                    }
                }
            }
        }
    }

    private void actualizarResumenPrecio() {
        double base = (productoSeleccionado != null) ? productoSeleccionado.getPrecio() : 0.0;
        double totalExtras = 0.0;

        if (!modoPromocion) {
            for (Map.Entry<String, Integer> entry : extrasElegidos.entrySet()) {
                Insumo ins = inventario.get(entry.getKey());
                if (ins != null && entry.getValue() > 0) {
                    totalExtras += ins.getPrecioExtra() * entry.getValue();
                }
            }
        } else {
            for (Map<String, Integer> mapComp : extrasPorComponente.values()) {
                for (Map.Entry<String, Integer> entry : mapComp.entrySet()) {
                    Insumo ins = inventario.get(entry.getKey());
                    if (ins != null && entry.getValue() > 0) {
                        totalExtras += ins.getPrecioExtra() * entry.getValue();
                    }
                }
            }
        }

        double totalUnitario = base + totalExtras;
        int mult = unidadesAfectadasActuales();

        if (soloExtras && mult > 1) {
            lblDesglosePrecio.setText(String.format("Unit: Bs. %.2f (Base %.2f + Ext %.2f) × %d", totalUnitario, base, totalExtras, mult));
            lblTotalModal.setText(String.format("Bs. %.2f", totalUnitario * mult));
        } else {
            lblDesglosePrecio.setText(String.format("Base: %.2f  +  Extras: %.2f", base, totalExtras));
            lblTotalModal.setText(String.format("Bs. %.2f", totalUnitario));
        }

        boolean deshabilitar;
        if (modoPromocion) {
            deshabilitar = !soloExtras && calcularDisponibilidadPromocion(promocionObjetivo) <= 0;
        } else {
            deshabilitar = (productoSeleccionado == null);
        }

        if (btnAccionPrincipal != null) {
            btnAccionPrincipal.setDisable(deshabilitar);
            if (!soloExtras) {
                String textoBaseBtn = modoPromocion ? "➕ Agregar combo" : "➕ Agregar al carrito";
                btnAccionPrincipal.setText(deshabilitar
                        ? "Sin stock disponible"
                        : String.format("%s (Bs. %.2f)", textoBaseBtn, totalUnitario));
            }
        }
    }

    private void confirmarSoloExtrasYCerrar() {
        if (productoSeleccionado == null) return;
        ajustarExtrasPorStock();
        confirmado = true;
        stage.close();
    }

    private List<ExtraSeleccionado> construirListaExtrasSeleccionados() {
        List<ExtraSeleccionado> lista = new ArrayList<>();
        if (!modoPromocion) {
            for (Map.Entry<String, Integer> entry : extrasElegidos.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    Insumo ins = inventario.get(entry.getKey());
                    if (ins != null) {
                        lista.add(ExtraSeleccionado.desdeInsumo(ins, entry.getValue()));
                    }
                }
            }
        } else {
            for (ComponenteCombo comp : componentesCombo) {
                Map<String, Integer> mapComp = extrasPorComponente.get(comp.indice);
                if (mapComp == null || mapComp.isEmpty()) continue;
                for (Map.Entry<String, Integer> entry : mapComp.entrySet()) {
                    if (entry.getValue() != null && entry.getValue() > 0) {
                        Insumo ins = inventario.get(entry.getKey());
                        if (ins != null) {
                            String nombreEtiquetado = ins.getNombre() + " [" + comp.etiqueta + "]";
                            lista.add(new ExtraSeleccionado(
                                    ins.getCodigo(),
                                    nombreEtiquetado,
                                    ins.getPrecioExtra(),
                                    ins.getCantidadExtra(),
                                    ins.getUnidad() != null ? ins.getUnidad() : "",
                                    entry.getValue()
                            ));
                        }
                    }
                }
            }
        }
        return lista;
    }

    private int calcularDisponibilidadPromocion(Promocion promo) {
        if (promo == null || promo.getProductosCombo() == null || promo.getProductosCombo().isEmpty()) {
            return 0;
        }
        Map<Integer, Integer> prodPorCombo = new HashMap<>();
        Map<Integer, Producto> prodRef = new HashMap<>();
        Map<String, Double> insPorCombo = new HashMap<>();

        for (DetalleCombo dc : promo.getProductosCombo()) {
            if (dc == null || dc.getProducto() == null || dc.getCantidad() <= 0) continue;
            Producto sub = dc.getProducto();
            if (sub.tieneReceta() && sub.getReceta() != null && !sub.getReceta().getIngredientes().isEmpty()) {
                for (Map.Entry<String, Double> entry : sub.getReceta().getIngredientes().entrySet()) {
                    if (entry.getValue() > 0) {
                        insPorCombo.merge(entry.getKey(), entry.getValue() * dc.getCantidad(), Double::sum);
                    }
                }
            } else {
                prodPorCombo.merge(sub.getId(), dc.getCantidad(), Integer::sum);
                prodRef.put(sub.getId(), sub);
            }
        }

        int maxCombos = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Integer> e : prodPorCombo.entrySet()) {
            Producto sub = prodRef.get(e.getKey());
            int stockTotal = sub != null ? (int) sub.getStock() : 0;
            int libre = Math.max(0, stockTotal - prodReservados.getOrDefault(e.getKey(), 0));
            maxCombos = Math.min(maxCombos, libre / e.getValue());
        }
        for (Map.Entry<String, Double> e : insPorCombo.entrySet()) {
            Insumo ins = inventario.get(e.getKey());
            double stockReal = (ins != null && !ins.isVencido()) ? ins.getStockActual() : 0.0;
            double libre = Math.max(0.0, stockReal - insumosReservadosBase.getOrDefault(e.getKey(), 0.0));
            int posibles = (int) Math.floor((libre / e.getValue()) + 0.0001);
            maxCombos = Math.min(maxCombos, posibles);
        }
        return maxCombos == Integer.MAX_VALUE ? 0 : Math.max(0, maxCombos);
    }

    private int calcularDisponibilidadProducto(Producto p) {
        if (p.isPromocion() && p instanceof Promocion promo) {
            return calcularDisponibilidadPromocion(promo);
        }
        if (p.tieneReceta() && p.getReceta() != null) {
            if (p.getReceta().getIngredientes().isEmpty()) {
                return Math.max((int) p.getStock() - prodReservados.getOrDefault(p.getId(), 0), 0);
            }
            int maxPlatos = Integer.MAX_VALUE;
            for (Map.Entry<String, Double> entry : p.getReceta().getIngredientes().entrySet()) {
                String cod = entry.getKey();
                double cantNec = entry.getValue();
                if (cantNec <= 0) continue;

                Insumo ins = inventario.get(cod);
                double stockReal = (ins != null && !ins.isVencido()) ? ins.getStockActual() : 0.0;
                double libre = Math.max(0.0, stockReal - insumosReservadosBase.getOrDefault(cod, 0.0));
                int porciones = (int) Math.floor((libre / cantNec) + 0.0001);
                if (porciones < maxPlatos) maxPlatos = porciones;
            }
            return maxPlatos == Integer.MAX_VALUE ? 0 : maxPlatos;
        } else {
            int reservado = prodReservados.getOrDefault(p.getId(), 0);
            return Math.max((int) p.getStock() - reservado, 0);
        }
    }
}