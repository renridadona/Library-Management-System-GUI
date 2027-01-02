package main.java.library.uis.controllers.users.staffs;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class StaffDetailsController {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    @FXML private Label titleLabel;
    @FXML private TextField idField;
    @FXML private TextField accountIdField;
    @FXML private TextField roleField;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private ComboBox<Gender> genderComboBox;
    @FXML private TextField positionField;
    @FXML private DatePicker hiredAtPicker;
    @FXML private TextField hiredAtTimeField;
    @FXML private TextField salaryField;
    @FXML private TextField loanLimitField;
    @FXML private Button confirmButton;
    private Staff staff;
    private boolean editable;

    @FXML
    private void initialize() {
        genderComboBox.setItems(FXCollections.observableArrayList(Gender.values()));
    }

    public void configure(Staff staff) {
        configure(staff, false);
    }

    public void configure(Staff staff, boolean editable) {
        this.staff = staff;
        this.editable = editable;
        if (staff == null || staff.getUser() == null) {
            UiDialogs.showError("Staff details are unavailable.");
            return;
        }

        titleLabel.setText(editable ? "Update staff" : "Staff details");
        idField.setText(Integer.toString(staff.getId()));
        accountIdField.setText(Integer.toString(staff.getUserId()));
        roleField.setText(staff.getUser().getRole().toString());
        firstNameField.setText(staff.getUser().getFirstName());
        lastNameField.setText(staff.getUser().getLastName());
        emailField.setText(staff.getUser().getEmail());
        phoneField.setText(staff.getUser().getPhone());
        genderComboBox.setValue(staff.getUser().getGender());
        positionField.setText(staff.getPosition());
        hiredAtPicker.setValue(staff.getHiredAt() == null ? null : staff.getHiredAt().toLocalDate());
        hiredAtTimeField.setText(staff.getHiredAt() == null ? "" : staff.getHiredAt().format(TIME_FORMAT));
        salaryField.setText(staff.getSalary() == null ? "" : staff.getSalary().toPlainString());
        loanLimitField.setText(Integer.toString(staff.getMaxActiveLoans()));

        for (TextField field : new TextField[] { firstNameField, lastNameField, emailField, phoneField,
                positionField, salaryField, loanLimitField }) {
            field.setDisable(!editable);
        }
        genderComboBox.setDisable(!editable);
        hiredAtPicker.setDisable(!editable);
        hiredAtTimeField.setDisable(!editable);
        confirmButton.setVisible(editable);
        confirmButton.setManaged(editable);
    }

    @FXML
    private void confirm() {
        if (staff == null || !editable) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            User updates = new User();
            updates.setFirstName(firstNameField.getText());
            updates.setLastName(lastNameField.getText());
            updates.setEmail(emailField.getText());
            updates.setPhone(phoneField.getText());
            updates.setGender(genderComboBox.getValue());

            Staff profile = new Staff();
            profile.setId(staff.getId());
            profile.setUserId(staff.getUserId());
            profile.setPosition(positionField.getText());
            profile.setHiredAt(hiredAtPicker.getValue() == null ? null
                    : LocalDateTime.of(hiredAtPicker.getValue(),
                            LocalTime.parse(hiredAtTimeField.getText().trim(), TIME_FORMAT)));
            profile.setSalary(salaryField.getText().isBlank()
                    ? null
                    : new BigDecimal(salaryField.getText().trim()));
            profile.setMaxActiveLoans(Integer.parseInt(loanLimitField.getText().trim()));
            if (profile.getMaxActiveLoans() < 0
                    || (profile.getSalary() != null && profile.getSalary().signum() < 0)
                    || (profile.getHiredAt() != null && profile.getHiredAt().isAfter(LocalDateTime.now()))) {
                UiDialogs.showError("Loan limit and salary cannot be negative, and the hired date cannot be in the future.");
                return;
            }

            context.users.updateProfileByAdmin(context.getCurrentUser().getId(), staff.getUserId(), updates);
            context.staff.updateStaffByAdmin(context.getCurrentUser().getId(), profile);
            UiDialogs.close(idField);
        } catch (IllegalArgumentException exception) {
            UiDialogs.showError("Enter a valid salary and whole-number loan limit.");
        } catch (DateTimeException exception) {
            UiDialogs.showError("Enter the hired time in HH:mm format.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff details could not be updated.", exception);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(idField);
    }
}
