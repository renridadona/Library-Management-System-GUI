package main.java.library.uis.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.uis.UiContext;

public class LoginFormController {
    @FXML
    private TextField usernameField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label messageLabel;

    @FXML
    private void signIn() {
        char[] password = passwordField.getText().toCharArray();
        passwordField.clear();
        try {
            UiContext context = UiContext.get();
            context.setCurrentUser(context.users.authenticate(usernameField.getText(), password));
            context.showMain();
        } catch (LibraryException | IllegalArgumentException exception) {
            messageLabel.setText(exception.getMessage());
        } catch (IllegalStateException exception) {
            messageLabel.setText("The sign-in screen could not be opened: " + exception.getMessage());
        }
    }
}
