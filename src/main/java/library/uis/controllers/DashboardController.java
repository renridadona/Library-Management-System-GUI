package main.java.library.uis.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import main.java.library.exceptions.LibraryException;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class DashboardController {
    @FXML
    private Label welcomeLabel;
    @FXML
    private Label booksCountLabel;
    @FXML
    private Label loansCountLabel;
    @FXML
    private Label membersCountLabel;

    @FXML
    private void initialize() {
        UiContext context = UiContext.get();
        var user = context.getCurrentUser();
        welcomeLabel.setText("Welcome, " + user.getFirstName() + ".");
        try {
            booksCountLabel.setText(Integer.toString(context.books.listAll().size()));
            if (context.isStaffOrAdmin()) {
                loansCountLabel.setText(Integer.toString(context.loans.listAll().size()));
                membersCountLabel.setText(Integer.toString(context.members.listAll().size()));
            } else {
                loansCountLabel.setText(Integer.toString(
                        context.loans.listByBorrowerId(user.getId(), user.getId()).size()));
                membersCountLabel.setText("-");
            }
        } catch (LibraryException exception) {
            UiDialogs.showError("Dashboard data could not be loaded.", exception);
        }
    }
}
