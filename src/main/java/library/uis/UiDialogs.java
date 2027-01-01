package main.java.library.uis;

import java.io.IOException;
import java.util.function.Consumer;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.Region;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;
import main.java.library.uis.ViewLoader.LoadedView;

public final class UiDialogs {
    private UiDialogs() {
    }

    public static <T> T showModal(String resourcePath, String title, Class<T> controllerType,
            Consumer<T> configure) throws IOException {
        LoadedView<T> loaded = ViewLoader.load(resourcePath, controllerType);
        Stage dialog = new Stage();
        dialog.initOwner(UiContext.get().getPrimaryStage());
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(title);
        dialog.setScene(new Scene(loaded.view()));
        configure.accept(loaded.controller());
        dialog.showAndWait();
        return loaded.controller();
    }

    public static void close(Node source) {
        Stage stage = (Stage) source.getScene().getWindow();
        stage.close();
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    public static void showError(String message) {
        showAlert(Alert.AlertType.ERROR, message);
    }

    public static void showError(String message, Exception exception) {
        String details = exception.getMessage();
        showAlert(Alert.AlertType.ERROR, details == null || details.isBlank()
                ? message
                : message + System.lineSeparator() + details);
    }

    public static void showInformation(String message) {
        showAlert(Alert.AlertType.INFORMATION, message);
    }

    private static void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
