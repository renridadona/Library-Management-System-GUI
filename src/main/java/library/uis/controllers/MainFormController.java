package main.java.library.uis.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.controllers.profile.OwnPasswordResetFormController;
import main.java.library.uis.controllers.profile.UpdateOwnProfileFormController;
import main.java.library.uis.controllers.users.staffs.StaffDetailsController;

public class MainFormController {
    private static final String VIEWS = "/library/uis/views/";

    @FXML
    private StackPane contentArea;
    @FXML
    private Label currentUserLabel;
    @FXML
    private Button categoriesButton;
    @FXML
    private Button copiesButton;
    @FXML
    private Button membersButton;
    @FXML
    private Button staffButton;
    @FXML
    private Button loansButton;
    @FXML
    private Button finesButton;

    @FXML
    private void initialize() {
        UiContext context = UiContext.get();
        var user = context.getCurrentUser();
        currentUserLabel.setText(user.getFirstName() + " " + user.getLastName() + " (" + user.getRole() + ")");
        categoriesButton.setVisible(context.isStaffOrAdmin());
        categoriesButton.setManaged(context.isStaffOrAdmin());
        copiesButton.setVisible(context.isStaffOrAdmin());
        copiesButton.setManaged(context.isStaffOrAdmin());
        membersButton.setVisible(context.isStaffOrAdmin());
        membersButton.setManaged(context.isStaffOrAdmin());
        staffButton.setVisible(context.isAdmin());
        staffButton.setManaged(context.isAdmin());
        loansButton.setVisible(context.isStaffOrAdmin());
        loansButton.setManaged(context.isStaffOrAdmin());
        finesButton.setVisible(context.isStaffOrAdmin());
        finesButton.setManaged(context.isStaffOrAdmin());
    }

    public void attachContentArea() {
        UiContext.get().setContentArea(contentArea);
        showDashboard();
    }

    @FXML
    private void showDashboard() {
        UiContext.get().showPage(VIEWS + "DashboardView.fxml");
    }

    @FXML
    private void showBooks() {
        UiContext.get().showPage(VIEWS + "books/BookView.fxml");
    }

    @FXML
    private void showCategories() {
        UiContext.get().showPage(VIEWS + "categories/CategoryView.fxml");
    }

    @FXML
    private void showCopies() {
        UiContext.get().showPage(VIEWS + "books/BookCopyView.fxml");
    }

    @FXML
    private void showMembers() {
        UiContext.get().showPage(VIEWS + "users/members/MemberView.fxml");
    }

    @FXML
    private void showStaff() {
        UiContext.get().showPage(VIEWS + "users/staffs/StaffView.fxml");
    }

    @FXML
    private void showLoans() {
        UiContext.get().showPage(VIEWS + "loans/LoanView.fxml");
    }

    @FXML
    private void showFines() {
        UiContext.get().showPage(VIEWS + "loans/fines/FineView.fxml");
    }

    @FXML
    private void showBorrowingHistory() {
        UiContext.get().showOwnBorrowingHistory();
    }

    @FXML
    private void updateProfile() {
        UiContext context = UiContext.get();
        if (context.getCurrentUser().getRole() == main.java.library.models.users.Role.STAFF) {
            try {
                var profile = context.staff.findByUserId(context.getCurrentUser().getId());
                UiDialogs.showModal(VIEWS + "users/staffs/StaffDetailsModal.fxml", "My profile",
                        StaffDetailsController.class, controller -> controller.configure(profile));
            } catch (java.io.IOException | main.java.library.exceptions.LibraryException exception) {
                UiDialogs.showError("Your staff profile could not be opened.", exception);
            }
            return;
        }
        try {
            UiDialogs.showModal(VIEWS + "profile/UpdateOwnProfileFormModal.fxml", "Update profile",
                    UpdateOwnProfileFormController.class,
                    controller -> controller.configure(context.getCurrentUser()));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The profile form could not be opened.", exception);
        }
        initializeUserLabel();
    }

    @FXML
    private void changePassword() {
        try {
            UiDialogs.showModal(VIEWS + "profile/OwnPasswordResetFormModal.fxml", "Change password",
                    OwnPasswordResetFormController.class, controller -> {
                    });
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The password form could not be opened.", exception);
        }
    }

    @FXML
    private void logOut() {
        UiContext.get().showLogin();
    }

    private void initializeUserLabel() {
        var user = UiContext.get().getCurrentUser();
        currentUserLabel.setText(user.getFirstName() + " " + user.getLastName() + " (" + user.getRole() + ")");
    }
}
