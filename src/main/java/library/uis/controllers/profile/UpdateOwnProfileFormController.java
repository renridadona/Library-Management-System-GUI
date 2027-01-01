package main.java.library.uis.controllers.profile;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class UpdateOwnProfileFormController {
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private ComboBox<Gender> genderComboBox;
    private User account;
    private boolean memberProfileTarget;
    private boolean adminProfileTarget;

    @FXML
    private void initialize() {
        genderComboBox.setItems(FXCollections.observableArrayList(Gender.values()));
    }

    public void configure(User user) {
        account = user;
        firstNameField.setText(user.getFirstName());
        lastNameField.setText(user.getLastName());
        emailField.setText(user.getEmail());
        phoneField.setText(user.getPhone());
        genderComboBox.setValue(user.getGender());
    }

    public void configureMemberProfile(User user) {
        configure(user);
        memberProfileTarget = true;
    }

    public void configureAdminProfile(User user) {
        configure(user);
        adminProfileTarget = true;
    }

    @FXML
    private void save() {
        UiContext context = UiContext.get();
        User updates = new User();
        updates.setId(account.getId());
        updates.setFirstName(firstNameField.getText());
        updates.setLastName(lastNameField.getText());
        updates.setEmail(emailField.getText());
        updates.setPhone(phoneField.getText());
        updates.setGender(genderComboBox.getValue());
        try {
            if (memberProfileTarget) {
                context.users.updateMemberProfileByStaff(context.getCurrentUser().getId(), account.getId(), updates);
            } else if (adminProfileTarget) {
                context.users.updateProfileByAdmin(context.getCurrentUser().getId(), account.getId(), updates);
            } else if (account.getRole() == Role.MEMBER) {
                context.users.updateOwnMemberProfile(account.getId(), updates);
            } else {
                context.users.updateProfileByAdmin(context.getCurrentUser().getId(), account.getId(), updates);
            }
            account.setFirstName(updates.getFirstName().trim());
            account.setLastName(updates.getLastName().trim());
            account.setEmail(updates.getEmail().trim());
            account.setPhone(updates.getPhone());
            account.setGender(updates.getGender());
            if (!memberProfileTarget && !adminProfileTarget) {
                context.setCurrentUser(account);
            }
            UiDialogs.close(firstNameField);
        } catch (LibraryException exception) {
            UiDialogs.showError("Profile could not be updated.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(firstNameField);
    }

}
