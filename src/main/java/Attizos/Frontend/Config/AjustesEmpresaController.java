package Attizos.Frontend.Config;

import Attizos.Backend.Api.ApiClient;
import Attizos.Backend.Attizos.App;
import Attizos.Frontend.AlertaPersonalizada;
import Attizos.Frontend.DialogoPersonalizado;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;

public class AjustesEmpresaController implements Initializable {
    @FXML private TextField txtNombreNegocio;
    @FXML private TextField txtIpServidor;
    @FXML private Spinner<Integer> spnSegundosNotificacion;

    @FXML private CheckBox chkTieneCocina;
    @FXML private CheckBox chkImpresion;
    @FXML private VBox vboxSubImpresion;
    @FXML private CheckBox chkImprimirCliente;
    @FXML private CheckBox chkImprimirCocina;
    @FXML private CheckBox chkQrManual;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        spnSegundosNotificacion.setValueFactory(
            new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 60, 8)
        );
        spnSegundosNotificacion.focusedProperty().addListener((obs, eraFoco, esFoco) -> {
            if (!esFoco) {
                confirmarTextoSpinner();
            }
        });
        cargarDatosDesdeConfigApp();
    }

    private int confirmarTextoSpinner() {
        try {
            int valor = Integer.parseInt(spnSegundosNotificacion.getEditor().getText().trim());
            valor = Math.max(2, Math.min(60, valor));
            spnSegundosNotificacion.getValueFactory().setValue(valor);
            return valor;
        } catch (NumberFormatException e) {
            int actual = spnSegundosNotificacion.getValue() != null
                    ? spnSegundosNotificacion.getValue()
                    : ConfigurationApp.getSegundosNotificacion();
            spnSegundosNotificacion.getEditor().setText(String.valueOf(actual));
            return actual;
        }
    }

    private void cargarDatosDesdeConfigApp() {
        ConfigurationApp.cargarConfiguracion();

        txtNombreNegocio.setText(ConfigurationApp.getNombreRestaurante());
        txtIpServidor.setText(ConfigurationApp.getIpServidor());
        spnSegundosNotificacion.getValueFactory().setValue(ConfigurationApp.getSegundosNotificacion());

        chkTieneCocina.setSelected(ConfigurationApp.isTieneCocina());
        chkImpresion.setSelected(ConfigurationApp.isImpresionActivada());
        if (chkImprimirCliente != null) chkImprimirCliente.setSelected(ConfigurationApp.isImprimirTicketCliente());
        if (chkImprimirCocina != null) chkImprimirCocina.setSelected(ConfigurationApp.isImprimirTicketCocina());
        chkQrManual.setSelected(ConfigurationApp.isQrManual());

        actualizarTextosChecks(null);
    }

    @FXML
    private void actualizarTextosChecks(ActionEvent event) {
        chkTieneCocina.setText(chkTieneCocina.isSelected()
                ? "👨‍🍳 Módulo de Cocina: ACTIVADO"
                : "👨‍🍳 Módulo de Cocina: DESACTIVADO");

        // Si el usuario activa la impresión maestra y ambos sub-tickets estaban apagados, reactivamos ambos
        if (event != null && event.getSource() == chkImpresion && chkImpresion.isSelected()) {
            if (chkImprimirCliente != null && chkImprimirCocina != null
                    && !chkImprimirCliente.isSelected() && !chkImprimirCocina.isSelected()) {
                chkImprimirCliente.setSelected(true);
                chkImprimirCocina.setSelected(true);
            }
        }

        // Si el usuario desmarca ambos sub-tickets manualmente, apagamos la impresión maestra
        if (event != null && (event.getSource() == chkImprimirCliente || event.getSource() == chkImprimirCocina)) {
            if (chkImprimirCliente != null && chkImprimirCocina != null
                    && !chkImprimirCliente.isSelected() && !chkImprimirCocina.isSelected()) {
                chkImpresion.setSelected(false);
            }
        }

        boolean impActiva = chkImpresion.isSelected();
        chkImpresion.setText(impActiva
                ? "🖨️ Impresión de Tickets: ACTIVADA"
                : "🖨️ Impresión de Tickets: DESACTIVADA");

        if (vboxSubImpresion != null) {
            vboxSubImpresion.setDisable(!impActiva);
            vboxSubImpresion.setOpacity(impActiva ? 1.0 : 0.5);
        }
        if (chkImprimirCliente != null) {
            chkImprimirCliente.setText(chkImprimirCliente.isSelected()
                    ? "🧾 Ticket Cliente: ACTIVADO"
                    : "🧾 Ticket Cliente: DESACTIVADO");
        }
        if (chkImprimirCocina != null) {
            chkImprimirCocina.setText(chkImprimirCocina.isSelected()
                    ? "🍳 Ticket Comanda (Cocina): ACTIVADO"
                    : "🍳 Ticket Comanda (Cocina): DESACTIVADO");
        }

        chkQrManual.setText(chkQrManual.isSelected()
                ? "📱 Cobro QR: MANUAL (QR impreso)"
                : "📱 Cobro QR: AUTOMÁTICO (Servidor)");
    }

    @FXML
    private void confirmarYGuardar(ActionEvent event) {
        int nuevosSegundos = confirmarTextoSpinner();
        String nuevoNombre = txtNombreNegocio.getText().trim();
        if (nuevoNombre.isEmpty()) {
            AlertaPersonalizada.mostrarAlerta("Campo Obligatorio", "El nombre del restaurante no puede quedar vacío.", Alert.AlertType.WARNING);
            return;
        }

        String nuevaIp = txtIpServidor.getText().trim();
        if (nuevaIp.isEmpty()) nuevaIp = "localhost";

        boolean nuevaCocina = chkTieneCocina.isSelected();
        boolean nuevaImpresion = chkImpresion.isSelected();
        boolean nuevoImpCliente = chkImprimirCliente != null ? chkImprimirCliente.isSelected() : true;
        boolean nuevoImpCocina = chkImprimirCocina != null ? chkImprimirCocina.isSelected() : true;
        boolean nuevoQrManual = chkQrManual.isSelected();

        StringBuilder cambios = new StringBuilder();
        boolean hayCambios = false;

        if (!nuevoNombre.equals(ConfigurationApp.getNombreRestaurante())) {
            cambios.append("• Nombre: ").append(ConfigurationApp.getNombreRestaurante()).append(" ➔ ").append(nuevoNombre).append("\n");
            hayCambios = true;
        }
        if (!nuevaIp.equals(ConfigurationApp.getIpServidor())) {
            cambios.append("• IP Servidor: ").append(ConfigurationApp.getIpServidor()).append(" ➔ ").append(nuevaIp).append("\n");
            hayCambios = true;
        }
        if (nuevaCocina != ConfigurationApp.isTieneCocina()) {
            cambios.append("• Módulo Cocina: ").append(nuevaCocina ? "Habilitado" : "Deshabilitado").append("\n");
            hayCambios = true;
        }
        if (nuevaImpresion != ConfigurationApp.isImpresionActivada()) {
            cambios.append("• Impresión Tickets: ").append(nuevaImpresion ? "Habilitada" : "Deshabilitada").append("\n");
            hayCambios = true;
        }
        if (nuevoImpCliente != ConfigurationApp.isImprimirTicketCliente()) {
            cambios.append("• Ticket Cliente: ").append(nuevoImpCliente ? "Activado" : "Desactivado").append("\n");
            hayCambios = true;
        }
        if (nuevoImpCocina != ConfigurationApp.isImprimirTicketCocina()) {
            cambios.append("• Ticket Comanda (Cocina): ").append(nuevoImpCocina ? "Activado" : "Desactivado").append("\n");
            hayCambios = true;
        }
        if (nuevosSegundos != ConfigurationApp.getSegundosNotificacion()) {
            cambios.append("• Duración Notificación: ")
                   .append(ConfigurationApp.getSegundosNotificacion())
                   .append("s ➔ ")
                   .append(nuevosSegundos)
                   .append("s\n");
            hayCambios = true;
        }
        if (nuevoQrManual != ConfigurationApp.isQrManual()) {
            cambios.append("• Cobro QR: ")
                .append(nuevoQrManual ? "Manual (QR impreso)" : "Automático (Servidor)")
                .append("\n");
            hayCambios = true;
        }

        if (!hayCambios) {
            AlertaPersonalizada.mostrarAlerta("Sin Modificaciones", "No has realizado ningún cambio en la configuración.", Alert.AlertType.INFORMATION);
            return;
        }

        Optional<ButtonType> respuesta = DialogoPersonalizado.mostrarDialogoConfirmacion(
                "Confirmar Modificaciones",
                "¿Estás seguro de aplicar los siguientes cambios?",
                cambios.toString().trim()
        );

        if (respuesta.isPresent() && respuesta.get() == ButtonType.OK) {
            ejecutarGuardadoEnNubeYLocal(nuevoNombre, nuevaIp, nuevaCocina, nuevaImpresion, nuevosSegundos, nuevoQrManual, nuevoImpCliente, nuevoImpCocina);
        }
    }

    private void ejecutarGuardadoEnNubeYLocal(String nuevoNombre, String nuevaIp, boolean nuevaCocina,
                                              boolean nuevaImpresion, int nuevosSegundos, boolean nuevoQrManual,
                                              boolean nuevoImpCliente, boolean nuevoImpCocina) {

        if (!nuevaIp.equals(ConfigurationApp.getIpServidor()) && !nuevaIp.equalsIgnoreCase("localhost")) {
            System.out.println("🔄 Verificando nueva IP del servidor: " + nuevaIp);
            if (!ValidadorCredenciales.probarServidorCentral(nuevaIp)) {
                AlertaPersonalizada.mostrarAlerta(
                        "IP Inválida o Inaccesible",
                        "La nueva dirección IP (" + nuevaIp + ") no responde.\nNo se puede guardar esta IP porque la terminal perdería conexión con la base de datos.",
                        Alert.AlertType.ERROR
                );
                return;
            }
        }

        ConfigurationApp.guardarConfiguracionNueva(nuevaCocina, nuevaImpresion, nuevaIp, nuevoNombre,
                nuevosSegundos, nuevoQrManual, nuevoImpCliente, nuevoImpCocina);

        App.setNombre(nuevoNombre);
        if (App.attizos != null) {
            App.getAttizos().setNombre(nuevoNombre);
        }
        ApiClient.configurarIpServidor(nuevaIp);

        AlertaPersonalizada.mostrarAlerta(
                "Ajustes Guardados",
                "La configuración del sistema se actualizó correctamente.",
                Alert.AlertType.INFORMATION
        );

        cerrarVentana(null);
    }

    @FXML
    private void cerrarVentana(ActionEvent event) {
        Stage stage = (Stage) txtNombreNegocio.getScene().getWindow();
        stage.close();
    }
}