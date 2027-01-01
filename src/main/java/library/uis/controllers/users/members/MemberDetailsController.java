package main.java.library.uis.controllers.users.members;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.controllers.profile.UpdateOwnProfileFormController;
import main.java.library.uis.controllers.users.shared.PasswordResetFormController;

public class MemberDetailsController {
    @FXML private Label nameLabel;
    @FXML private Label emailLabel;
    @FXML private Label phoneLabel;
    @FXML private Label statusLabel;
    @FXML private ComboBox<MemberStatus> statusComboBox;
    @FXML private TextField loanLimitField;
    @FXML private Button editProfileButton;
    @FXML private Button resetPasswordButton;
    private Member member;

    @FXML
    private void initialize() {
        statusComboBox.setItems(javafx.collections.FXCollections.observableArrayList(MemberStatus.values()));
    }

    public void configure(Member member) {
        this.member = member;
        if (member == null || member.getUser() == null) {
            UiDialogs.showError("Member details are unavailable.");
            return;
        }
        nameLabel.setText(member.getUser().getFirstName() + " " + member.getUser().getLastName());
        emailLabel.setText(member.getUser().getEmail());
        phoneLabel.setText(member.getUser().getPhone() == null ? "-" : member.getUser().getPhone());
        statusLabel.setText(member.getStatus() + " - loan limit " + member.getMaxActiveLoans());
        statusComboBox.setValue(member.getStatus());
        loanLimitField.setText(Integer.toString(member.getMaxActiveLoans()));
        editProfileButton.setVisible(UiContext.get().isStaffOrAdmin());
        editProfileButton.setManaged(UiContext.get().isStaffOrAdmin());
        resetPasswordButton.setVisible(UiContext.get().isAdmin());
        resetPasswordButton.setManaged(UiContext.get().isAdmin());
    }

    @FXML
    private void editProfile() {
        if (member == null) return;
        try {
            UiDialogs.showModal("/library/uis/views/profile/UpdateOwnProfileFormModal.fxml",
                    "Edit member profile", UpdateOwnProfileFormController.class,
                    controller -> controller.configureMemberProfile(member.getUser()));
            configure(member);
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The member profile form could not be opened.", exception);
        }
    }

    @FXML
    private void borrowingHistory() {
        if (member != null) {
            UiContext.get().showBorrowingHistoryFor(member.getUserId());
            UiDialogs.close(nameLabel);
        }
    }

    @FXML
    private void resetPassword() {
        if (member == null) {
            return;
        }
        try {
            UiDialogs.showModal("/library/uis/views/users/shared/PasswordResetFormModal.fxml",
                    "Reset member password", PasswordResetFormController.class,
                    controller -> controller.configure(member.getUserId()));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The password-reset form could not be opened.", exception);
        }
    }

    @FXML
    private void saveSettings() {
        if (member == null) {
            return;
        }
        if (statusComboBox.getValue() == null) {
            UiDialogs.showError("Select a member status.");
            return;
        }
        try {
            UiContext context = UiContext.get();
            int loanLimit = Integer.parseInt(loanLimitField.getText().trim());
            context.members.updateMemberByStaff(context.getCurrentUser().getId(), member.getId(),
                    statusComboBox.getValue(), loanLimit);
            member.setStatus(statusComboBox.getValue());
            member.setMaxActiveLoans(loanLimit);
            configure(member);
        } catch (NumberFormatException exception) {
            UiDialogs.showError("The loan limit must be a whole number.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Member settings could not be saved.", exception);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(nameLabel);
    }

}
