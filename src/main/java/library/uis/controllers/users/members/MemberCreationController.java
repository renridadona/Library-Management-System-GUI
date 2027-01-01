package main.java.library.uis.controllers.users.members;

import java.util.Arrays;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class MemberCreationController {
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private ComboBox<Gender> genderComboBox;
    @FXML private PasswordField passwordField;

    @FXML
    private void initialize() {
        genderComboBox.setItems(FXCollections.observableArrayList(Gender.values()));
    }

    @FXML
    private void save() {
        User user = new User();
        user.setFirstName(firstNameField.getText());
        user.setLastName(lastNameField.getText());
        user.setEmail(emailField.getText());
        user.setPhone(phoneField.getText());
        user.setGender(genderComboBox.getValue());
        user.setRole(Role.MEMBER);
        char[] password = passwordField.getText().toCharArray();
        passwordField.clear();
        try {
            UiContext context = UiContext.get();
            context.members.registerMember(context.getCurrentUser().getId(), user, password);
            UiDialogs.close(firstNameField);
        } catch (LibraryException exception) {
            UiDialogs.showError("Member account could not be created.", exception);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(firstNameField);
    }

}
