package main.java.library.uis.controllers.users.staffs;

import java.util.ArrayList;
import java.util.List;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.controllers.users.shared.PasswordResetFormController;

public class StaffController {
    @FXML private TextField searchField;
    @FXML private TableView<Staff> staffTable;
    @FXML private TableColumn<Staff, Integer> idColumn;
    @FXML private TableColumn<Staff, Integer> accountIdColumn;
    @FXML private TableColumn<Staff, String> nameColumn;
    @FXML private TableColumn<Staff, String> emailColumn;
    @FXML private TableColumn<Staff, String> positionColumn;
    @FXML private TableColumn<Staff, String> roleColumn;
    @FXML private TableColumn<Staff, ?> hiredAtColumn;
    @FXML private TableColumn<Staff, Integer> maxActiveLoansColumn;
    @FXML private Button createButton;
    private List<Staff> allStaff = new ArrayList<>();

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        accountIdColumn.setCellValueFactory(new PropertyValueFactory<>("userId"));
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getUser().getFirstName() + " " + cell.getValue().getUser().getLastName()));
        emailColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getUser().getEmail()));
        positionColumn.setCellValueFactory(new PropertyValueFactory<>("position"));
        roleColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getUser().getRole().toString()));
        hiredAtColumn.setCellValueFactory(new PropertyValueFactory<>("hiredAt"));
        maxActiveLoansColumn.setCellValueFactory(new PropertyValueFactory<>("maxActiveLoans"));
        boolean isAdmin = UiContext.get().isAdmin();
        createButton.setVisible(isAdmin);
        createButton.setManaged(isAdmin);
        TableContextMenus.install(staffTable, staff -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showDetails());
            MenuItem borrowingHistory = new MenuItem("Borrowing History");
            borrowingHistory.setOnAction(event -> showBorrowingHistory());
            MenuItem updateProfile = new MenuItem("Update Profile");
            updateProfile.setVisible(isAdmin);
            updateProfile.setOnAction(event -> updateProfile());
            MenuItem resetPassword = new MenuItem("Reset Password");
            resetPassword.setVisible(isAdmin);
            resetPassword.setOnAction(event -> resetPassword());
            MenuItem toggleActive = new MenuItem("Deactivate/Activate");
            toggleActive.setVisible(isAdmin);
            toggleActive.setOnAction(event -> toggleActive());
            MenuItem toggleRole = new MenuItem("Promote/Demote Staff (Change roles)");
            toggleRole.setVisible(isAdmin);
            toggleRole.setOnAction(event -> toggleRole());
            return new ContextMenu(details, borrowingHistory, updateProfile, resetPassword, toggleActive, toggleRole);
        });
        refresh();
    }

    private void refresh() {
        try {
            allStaff = UiContext.get().staff.listAll();
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff accounts could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim();
        staffTable.getItems().setAll(allStaff.stream()
                .filter(staff -> query.isEmpty() || Integer.toString(staff.getId()).contains(query))
                .toList());
    }

    @FXML
    private void createStaff() {
        try {
            UiDialogs.showModal("/library/uis/views/users/staffs/StaffCreationModal.fxml",
                    "Create staff account", StaffCreationController.class, controller -> {
                    });
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The staff form could not be opened.", exception);
        }
    }

    @FXML
    private void showDetails() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a staff account first.");
            return;
        }
        try {
            Staff details = UiContext.get().staff.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/users/staffs/StaffDetailsModal.fxml",
                    "Staff details", StaffDetailsController.class,
                    controller -> controller.configure(details, false));
            refresh();
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Staff details could not be opened.", exception);
        }
    }

    private void showBorrowingHistory() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            UiContext.get().showBorrowingHistoryFor(selected.getUserId());
        }
    }

    private void updateProfile() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            Staff details = UiContext.get().staff.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/users/staffs/StaffDetailsModal.fxml",
                    "Edit staff profile", StaffDetailsController.class,
                    controller -> controller.configure(details, true));
            refresh();
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Staff profile could not be edited.", exception);
        }
    }

    private void resetPassword() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            UiDialogs.showModal("/library/uis/views/users/shared/PasswordResetFormModal.fxml",
                    "Reset staff password", PasswordResetFormController.class,
                    controller -> controller.configure(selected.getUserId()));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The password-reset form could not be opened.", exception);
        }
    }

    private void toggleActive() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        String action = selected.getUser().isActive() ? "Deactivate" : "Reactivate";
        if (!UiDialogs.confirm(action + " staff account", action + " this account?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.users.setActiveStatusByAdmin(context.getCurrentUser().getId(), selected.getUserId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff account status could not be changed.", exception);
        }
    }

    private void toggleRole() {
        Staff selected = staffTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        Role nextRole = selected.getUser().getRole() == Role.ADMIN ? Role.STAFF : Role.ADMIN;
        if (!UiDialogs.confirm("Change staff role", "Change this account's role to " + nextRole + "?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            if (selected.getUser().getRole() == Role.ADMIN) {
                context.staff.demoteAdmin(context.getCurrentUser().getId(), selected.getUserId());
            } else {
                context.staff.promoteToAdmin(context.getCurrentUser().getId(), selected.getUserId());
            }
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Staff role could not be changed.", exception);
        }
    }
}
