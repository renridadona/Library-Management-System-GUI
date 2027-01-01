package main.java.library.uis.controllers.users.staffs;

import java.math.BigDecimal;
import java.util.Arrays;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class StaffCreationController {
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private ComboBox<Gender> genderComboBox;
    @FXML private ComboBox<Role> roleComboBox;
    @FXML private TextField positionField;
    @FXML private TextField salaryField;
    @FXML private TextField loanLimitField;
    @FXML private PasswordField passwordField;
    private Staff existingStaff;

    @FXML
    private void initialize() {
        genderComboBox.setItems(FXCollections.observableArrayList(Gender.values()));
        roleComboBox.setItems(FXCollections.observableArrayList(Role.STAFF, Role.ADMIN));
        roleComboBox.setValue(Role.STAFF);
        loanLimitField.setText("5");
    }

    public void configure(Staff staff) {
        existingStaff = staff;
        if (staff == null) {
            return;
        }
        firstNameField.setText(staff.getUser().getFirstName());
        lastNameField.setText(staff.getUser().getLastName());
        emailField.setText(staff.getUser().getEmail());
        phoneField.setText(staff.getUser().getPhone());
        genderComboBox.setValue(staff.getUser().getGender());
        roleComboBox.setValue(staff.getUser().getRole());
        firstNameField.setDisable(true);
        lastNameField.setDisable(true);
        emailField.setDisable(true);
        phoneField.setDisable(true);
        genderComboBox.setDisable(true);
        roleComboBox.setDisable(true);
        positionField.setText(staff.getPosition());
        salaryField.setText(staff.getSalary() == null ? "" : staff.getSalary().toPlainString());
        loanLimitField.setText(Integer.toString(staff.getMaxActiveLoans()));
        passwordField.setDisable(true);
    }

    @FXML
    private void save() {
        try {
            UiContext context = UiContext.get();
            Staff profile = new Staff();
            User account = existingStaff == null ? new User() : existingStaff.getUser();
            account.setFirstName(firstNameField.getText());
            account.setLastName(lastNameField.getText());
            account.setEmail(emailField.getText());
            account.setPhone(phoneField.getText());
            account.setGender(genderComboBox.getValue());
            if (existingStaff == null) {
                account.setRole(roleComboBox.getValue());
            }
            profile.setUser(account);
            profile.setPosition(positionField.getText());
            profile.setSalary(salaryField.getText().isBlank()
                    ? null
                    : new BigDecimal(salaryField.getText().trim()));
            profile.setMaxActiveLoans(Integer.parseInt(loanLimitField.getText().trim()));
            if (existingStaff != null) {
                profile.setId(existingStaff.getId());
                profile.setUserId(existingStaff.getUserId());
                context.staff.updateStaffByAdmin(context.getCurrentUser().getId(), profile);
            } else {
                char[] password = passwordField.getText().toCharArray();
                passwordField.clear();
                Role selectedRole = roleComboBox.getValue();
                try {
                    if (selectedRole == Role.ADMIN) {
                        context.staff.provisionAdmin(context.getCurrentUser().getId(), account, password, profile);
                    } else {
                        context.staff.registerStaff(context.getCurrentUser().getId(), account, password, profile);
                    }
                } finally {
                    Arrays.fill(password, '\0');
                }
            }
            UiDialogs.close(firstNameField);
        } catch (IllegalArgumentException exception) {
            UiDialogs.showError("Enter a valid salary and whole-number loan limit.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff account could not be saved.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(firstNameField);
    }
}
