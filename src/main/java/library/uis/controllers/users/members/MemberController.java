package main.java.library.uis.controllers.users.members;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.User;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.controllers.users.shared.PasswordResetFormController;

public class MemberController {
    @FXML private TextField searchField;
    @FXML private TableView<Member> memberTable;
    @FXML private TableColumn<Member, Integer> idColumn;
    @FXML private TableColumn<Member, String> membershipNumberColumn;
    @FXML private TableColumn<Member, ?> joinedColumn;
    @FXML private TableColumn<Member, String> nameColumn;
    @FXML private TableColumn<Member, String> emailColumn;
    @FXML private TableColumn<Member, String> phoneColumn;
    @FXML private TableColumn<Member, Integer> accountIdColumn;
    @FXML private TableColumn<Member, Integer> maxActiveLoansColumn;
    @FXML private Button addButton;
    private List<Member> allMembers = new ArrayList<>();

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        membershipNumberColumn.setCellValueFactory(new PropertyValueFactory<>("membershipNumber"));
        joinedColumn.setCellValueFactory(new PropertyValueFactory<>("joinedAt"));
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(fullName(cell.getValue().getUser())));
        emailColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                nullToDash(cell.getValue().getUser().getEmail())));
        phoneColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                nullToDash(cell.getValue().getUser().getPhone())));
        accountIdColumn.setCellValueFactory(new PropertyValueFactory<>("userId"));
        maxActiveLoansColumn.setCellValueFactory(new PropertyValueFactory<>("maxActiveLoans"));
        boolean canManage = UiContext.get().isStaffOrAdmin();
        boolean isAdmin = UiContext.get().isAdmin();
        addButton.setVisible(canManage);
        addButton.setManaged(canManage);
        TableContextMenus.install(memberTable, member -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showDetails());
            MenuItem borrowingHistory = new MenuItem("Borrowing History");
            borrowingHistory.setOnAction(event -> showBorrowingHistory());
            MenuItem updateProfile = new MenuItem("Update Profile");
            updateProfile.setVisible(canManage);
            updateProfile.setOnAction(event -> updateProfile());
            MenuItem suspend = new MenuItem(
                    member.getStatus() == MemberStatus.ACTIVE ? "Suspend" : "Unsuspend");
            suspend.setVisible(canManage);
            suspend.setOnAction(event -> toggleSuspension());
            MenuItem resetPassword = new MenuItem("Reset Password");
            resetPassword.setVisible(isAdmin);
            resetPassword.setOnAction(event -> resetPassword());
            MenuItem toggleActive = new MenuItem(
                    member.getUser().isActive() ? "Deactivate" : "Reactivate");
            toggleActive.setVisible(isAdmin);
            toggleActive.setOnAction(event -> toggleActive());
            return new ContextMenu(details, borrowingHistory, updateProfile, suspend, resetPassword, toggleActive);
        });
        refresh();
    }

    private void refresh() {
        try {
            allMembers = UiContext.get().members.listAll();
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Members could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        memberTable.getItems().setAll(allMembers.stream()
                .filter(member -> query.isEmpty()
                        || (member.getMembershipNumber() != null
                                && member.getMembershipNumber().toLowerCase(Locale.ROOT).contains(query)))
                .toList());
    }

    @FXML
    private void createMember() {
        try {
            UiDialogs.showModal("/library/uis/views/users/members/MemberCreationModal.fxml",
                    "Create member", MemberCreationController.class, controller -> {
                    });
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The member form could not be opened.", exception);
        }
    }

    @FXML
    private void showDetails() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a member first.");
            return;
        }
        try {
            Member details = UiContext.get().members.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/users/members/MemberDetailsModal.fxml",
                    "Member details", MemberDetailsController.class,
                    controller -> controller.configure(details, false));
            refresh();
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Member details could not be opened.", exception);
        }
    }

    private static String fullName(User user) {
        return user == null ? "-" : user.getFirstName() + " " + user.getLastName();
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private void updateProfile() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            Member details = UiContext.get().members.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/users/members/MemberDetailsModal.fxml",
                    "Edit member profile", MemberDetailsController.class,
                    controller -> controller.configure(details, true));
            refresh();
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("The member profile could not be edited.", exception);
        }
    }

    private void showBorrowingHistory() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            UiContext.get().showBorrowingHistoryFor(selected.getUserId());
        }
    }

    private void toggleSuspension() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        MemberStatus nextStatus = selected.getStatus() == MemberStatus.ACTIVE
                ? MemberStatus.SUSPENDED
                : MemberStatus.ACTIVE;
        if (!UiDialogs.confirm(nextStatus == MemberStatus.SUSPENDED ? "Suspend member" : "Unsuspend member",
                (nextStatus == MemberStatus.SUSPENDED ? "Suspend " : "Unsuspend ")
                        + fullName(selected.getUser()) + "?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.members.updateMemberByStaff(context.getCurrentUser().getId(), selected.getId(),
                    nextStatus, selected.getMaxActiveLoans());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Member status could not be changed.", exception);
        }
    }

    private void resetPassword() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            UiDialogs.showModal("/library/uis/views/users/shared/PasswordResetFormModal.fxml",
                    "Reset member password", PasswordResetFormController.class,
                    controller -> controller.configure(selected.getUserId()));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The password-reset form could not be opened.", exception);
        }
    }

    private void toggleActive() {
        Member selected = memberTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        String action = selected.getUser().isActive() ? "Deactivate" : "Reactivate";
        if (!UiDialogs.confirm(action + " member account", action + " this account?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.users.setActiveStatusByAdmin(context.getCurrentUser().getId(), selected.getUserId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Member account status could not be changed.", exception);
        }
    }

}
