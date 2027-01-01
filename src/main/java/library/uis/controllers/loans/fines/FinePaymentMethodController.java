package main.java.library.uis.controllers.loans.fines;

import java.io.IOException;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import main.java.library.models.loans.PaymentMethod;

public class FinePaymentMethodController {

    @FXML
    private ComboBox<PaymentMethod> paymentMethodComboBox;

    private PaymentMethod selectedPaymentMethod;

    @FXML
    private void initialize() {
        paymentMethodComboBox.setItems(
                FXCollections.observableArrayList(PaymentMethod.values()));
    }

    public static PaymentMethod showAndWait(Window owner) throws IOException {
        FXMLLoader loader = new FXMLLoader(FinePaymentMethodController.class
                .getResource("/library/uis/views/loans/fines/FinePaymentMethodModal.fxml"));
        Parent content = loader.load();

        Stage dialog = new Stage();
        if (owner != null) {
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.initOwner(owner);
        } else {
            dialog.initModality(Modality.APPLICATION_MODAL);
        }
        dialog.setTitle("Record fine payment");
        dialog.setScene(new Scene(content));
        dialog.showAndWait();
        return loader.<FinePaymentMethodController>getController().selectedPaymentMethod;
    }

    @FXML
    private void confirm() {
        PaymentMethod method = paymentMethodComboBox.getValue();
        if (method == null) {
            new Alert(Alert.AlertType.WARNING, "Choose a payment method to continue.")
                    .showAndWait();
            return;
        }
        selectedPaymentMethod = method;
        closeDialog();
    }

    @FXML
    private void cancel() {
        closeDialog();
    }

    private void closeDialog() {
        Stage dialog = (Stage) paymentMethodComboBox.getScene().getWindow();
        dialog.close();
    }
}
