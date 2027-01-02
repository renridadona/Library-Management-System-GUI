package main.java.library.uis.controllers.users.members;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.DateTimeException;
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
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class MemberDetailsController {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    @FXML private Label titleLabel;
    @FXML private TextField idField;
    @FXML private TextField accountIdField;
    @FXML private TextField membershipNumberField;
    @FXML private TextField roleField;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private ComboBox<Gender> genderComboBox;
    @FXML private ComboBox<MemberStatus> statusComboBox;
    @FXML private DatePicker joinedAtPicker;
    @FXML private TextField joinedAtTimeField;
    @FXML private TextField loanLimitField;
    @FXML private Button confirmButton;
    private Member member;
    private boolean editable;

    @FXML
    private void initialize() {
        genderComboBox.setItems(FXCollections.observableArrayList(Gender.values()));
        statusComboBox.setItems(FXCollections.observableArrayList(MemberStatus.values()));
    }

    public void configure(Member member) {
        configure(member, false);
    }

    public void configure(Member member, boolean editable) {
        this.member = member;
        this.editable = editable;
        if (member == null || member.getUser() == null) {
            UiDialogs.showError("Member details are unavailable.");
            return;
        }

        titleLabel.setText(editable ? "Update member" : "Member details");
        idField.setText(Integer.toString(member.getId()));
        accountIdField.setText(Integer.toString(member.getUserId()));
        membershipNumberField.setText(member.getMembershipNumber());
        roleField.setText(member.getUser().getRole().toString());
        firstNameField.setText(member.getUser().getFirstName());
        lastNameField.setText(member.getUser().getLastName());
        emailField.setText(member.getUser().getEmail());
        phoneField.setText(member.getUser().getPhone());
        genderComboBox.setValue(member.getUser().getGender());
        statusComboBox.setValue(member.getStatus());
        joinedAtPicker.setValue(member.getJoinedAt() == null ? null : member.getJoinedAt().toLocalDate());
        joinedAtTimeField.setText(member.getJoinedAt() == null ? "" : member.getJoinedAt().format(TIME_FORMAT));
        loanLimitField.setText(Integer.toString(member.getMaxActiveLoans()));

        for (TextField field : new TextField[] { firstNameField, lastNameField, emailField, phoneField,
                loanLimitField }) {
            field.setDisable(!editable);
        }
        genderComboBox.setDisable(!editable);
        statusComboBox.setDisable(!editable);
        joinedAtPicker.setDisable(!editable);
        joinedAtTimeField.setDisable(!editable);
        confirmButton.setVisible(editable);
        confirmButton.setManaged(editable);
    }

    @FXML
    private void confirm() {
        if (member == null || !editable) {
            return;
        }
        if (statusComboBox.getValue() == null) {
            UiDialogs.showError("Select a member status.");
            return;
        }
        try {
            UiContext context = UiContext.get();
            int loanLimit = Integer.parseInt(loanLimitField.getText().trim());
            if (loanLimit < 0) {
                UiDialogs.showError("The maximum active loans cannot be negative.");
                return;
            }
            LocalDateTime joinedAt = joinedAtPicker.getValue() == null ? null
                    : LocalDateTime.of(joinedAtPicker.getValue(),
                            LocalTime.parse(joinedAtTimeField.getText().trim(), TIME_FORMAT));
            if (joinedAt != null && joinedAt.isAfter(LocalDateTime.now())) {
                UiDialogs.showError("The joined date cannot be in the future.");
                return;
            }
            User updates = new User();
            updates.setFirstName(firstNameField.getText());
            updates.setLastName(lastNameField.getText());
            updates.setEmail(emailField.getText());
            updates.setPhone(phoneField.getText());
            updates.setGender(genderComboBox.getValue());

            context.users.updateMemberProfileByStaff(context.getCurrentUser().getId(), member.getUserId(), updates);
            context.members.updateMemberByStaff(context.getCurrentUser().getId(), member.getId(),
                    statusComboBox.getValue(), loanLimit, joinedAt);
            UiDialogs.close(idField);
        } catch (NumberFormatException exception) {
            UiDialogs.showError("The maximum active loans must be a whole number.");
        } catch (DateTimeException exception) {
            UiDialogs.showError("Enter the joined time in HH:mm format.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Member details could not be updated.", exception);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(idField);
    }
}
