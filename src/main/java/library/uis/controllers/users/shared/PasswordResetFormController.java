package main.java.library.uis.controllers.users.shared;

import java.util.Arrays;

import javafx.fxml.FXML;
import javafx.scene.control.PasswordField;
import main.java.library.exceptions.LibraryException;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class PasswordResetFormController {
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    private int targetUserId;

    public void configure(int targetUserId) {
        if (targetUserId <= 0) {
            throw new IllegalArgumentException("Target account id must be positive.");
        }
        this.targetUserId = targetUserId;
    }

    @FXML
    private void save() {
        char[] replacement = newPasswordField.getText().toCharArray();
        char[] confirmation = confirmPasswordField.getText().toCharArray();
        newPasswordField.clear();
        confirmPasswordField.clear();
        if (!Arrays.equals(replacement, confirmation)) {
            Arrays.fill(replacement, '\0');
            Arrays.fill(confirmation, '\0');
            UiDialogs.showError("The new password and confirmation do not match.");
            return;
        }
        Arrays.fill(confirmation, '\0');
        try {
            UiContext context = UiContext.get();
            context.users.resetUserPasswordByAdmin(context.getCurrentUser().getId(), targetUserId, replacement);
            UiDialogs.close(newPasswordField);
            UiDialogs.showInformation("Password reset.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Password could not be reset.", exception);
        } finally {
            Arrays.fill(replacement, '\0');
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(newPasswordField);
    }

}
