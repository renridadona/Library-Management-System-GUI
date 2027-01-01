package main.java.library.uis.controllers.users.staffs;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.controllers.profile.UpdateOwnProfileFormController;
import main.java.library.uis.controllers.users.shared.PasswordResetFormController;

public class StaffDetailsController {
    @FXML private Label nameLabel;
    @FXML private Label emailLabel;
    @FXML private Label phoneLabel;
    @FXML private Label roleLabel;
    @FXML private Label statusLabel;
    @FXML private Button roleButton;
    @FXML private Button activeButton;
    @FXML private Button editButton;
    @FXML private Button editAccountButton;
    @FXML private Button resetPasswordButton;
    private Staff staff;

    public void configure(Staff staff) {
        this.staff = staff;
        if (staff == null || staff.getUser() == null) {
            UiDialogs.showError("Staff details are unavailable.");
            return;
        }
        nameLabel.setText(staff.getUser().getFirstName() + " " + staff.getUser().getLastName());
        emailLabel.setText(staff.getUser().getEmail());
        phoneLabel.setText(staff.getUser().getPhone() == null ? "-" : staff.getUser().getPhone());
        roleLabel.setText(staff.getUser().getRole().toString());
        statusLabel.setText(staff.getUser().isActive() ? "Active" : "Inactive");
        roleButton.setVisible(UiContext.get().isAdmin());
        roleButton.setManaged(UiContext.get().isAdmin());
        activeButton.setVisible(UiContext.get().isAdmin());
        activeButton.setManaged(UiContext.get().isAdmin());
        editButton.setVisible(UiContext.get().isAdmin());
        editButton.setManaged(UiContext.get().isAdmin());
        editAccountButton.setVisible(UiContext.get().isAdmin());
        editAccountButton.setManaged(UiContext.get().isAdmin());
        resetPasswordButton.setVisible(UiContext.get().isAdmin());
        resetPasswordButton.setManaged(UiContext.get().isAdmin());
        roleButton.setText(staff.getUser().getRole() == Role.ADMIN ? "Demote administrator" : "Promote to administrator");
        activeButton.setText(staff.getUser().isActive() ? "Deactivate account" : "Reactivate account");
    }

    @FXML
    private void editStaff() {
        if (staff == null) return;
        try {
            UiDialogs.showModal("/library/uis/views/users/staffs/StaffCreationModal.fxml",
                    "Edit staff profile", StaffCreationController.class,
                    controller -> controller.configure(staff));
            staff = UiContext.get().staff.findById(staff.getId());
            configure(staff);
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Staff profile could not be edited.", exception);
        }
    }

    @FXML
    private void editAccount() {
        if (staff == null) return;
        try {
            UiDialogs.showModal("/library/uis/views/profile/UpdateOwnProfileFormModal.fxml",
                    "Edit staff account", UpdateOwnProfileFormController.class,
                    controller -> controller.configureAdminProfile(staff.getUser()));
            staff = UiContext.get().staff.findById(staff.getId());
            configure(staff);
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Staff account profile could not be updated.", exception);
        }
    }

    @FXML
    private void borrowingHistory() {
        if (staff != null) {
            UiContext.get().showBorrowingHistoryFor(staff.getUserId());
            UiDialogs.close(nameLabel);
        }
    }

    @FXML
    private void resetPassword() {
        if (staff == null) return;
        try {
            UiDialogs.showModal("/library/uis/views/users/shared/PasswordResetFormModal.fxml",
                    "Reset staff password", PasswordResetFormController.class,
                    controller -> controller.configure(staff.getUserId()));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The password-reset form could not be opened.", exception);
        }
    }

    @FXML
    private void toggleRole() {
        if (staff == null) return;
        Role nextRole = staff.getUser().getRole() == Role.ADMIN ? Role.STAFF : Role.ADMIN;
        if (!UiDialogs.confirm("Change staff role",
                "Change this account's role to " + nextRole + "?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            if (staff.getUser().getRole() == Role.ADMIN) {
                context.staff.demoteAdmin(context.getCurrentUser().getId(), staff.getUserId());
            } else {
                context.staff.promoteToAdmin(context.getCurrentUser().getId(), staff.getUserId());
            }
            staff = context.staff.findById(staff.getId());
            configure(staff);
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff role could not be changed.", exception);
        }
    }

    @FXML
    private void toggleActive() {
        if (staff == null) return;
        String action = staff.getUser().isActive() ? "Deactivate" : "Reactivate";
        if (!UiDialogs.confirm(action + " staff account", action + " this account?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.users.setActiveStatusByAdmin(context.getCurrentUser().getId(), staff.getUserId());
            staff = context.staff.findById(staff.getId());
            configure(staff);
        } catch (LibraryException exception) {
            UiDialogs.showError("Account status could not be changed.", exception);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(nameLabel);
    }
}
