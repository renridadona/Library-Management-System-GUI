package main.java.library.uis.controllers.profile;

import java.util.Arrays;

import javafx.fxml.FXML;
import javafx.scene.control.PasswordField;
import main.java.library.exceptions.LibraryException;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class OwnPasswordResetFormController {
    @FXML private PasswordField currentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;

    @FXML
    private void save() {
        char[] current = currentPasswordField.getText().toCharArray();
        char[] replacement = newPasswordField.getText().toCharArray();
        char[] confirmation = confirmPasswordField.getText().toCharArray();
        currentPasswordField.clear();
        newPasswordField.clear();
        confirmPasswordField.clear();
        if (!Arrays.equals(replacement, confirmation)) {
            Arrays.fill(current, '\0');
            Arrays.fill(replacement, '\0');
            Arrays.fill(confirmation, '\0');
            UiDialogs.showError("The new password and confirmation do not match.");
            return;
        }
        Arrays.fill(confirmation, '\0');
        try {
            UiContext context = UiContext.get();
            context.users.changeOwnPassword(context.getCurrentUser().getId(), current, replacement);
            UiDialogs.close(currentPasswordField);
            UiDialogs.showInformation("Password changed.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Password could not be changed.", exception);
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(replacement, '\0');
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(currentPasswordField);
    }

}
