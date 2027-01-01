package main.java.library.uis.controllers.loans;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import main.java.library.models.loans.Loan;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class LoanDetailsController {
    @FXML private Label borrowerLabel;
    @FXML private Label bookLabel;
    @FXML private Label copyLabel;
    @FXML private Label checkoutDateLabel;
    @FXML private Label dueDateLabel;
    @FXML private Label returnDateLabel;
    @FXML private Label statusLabel;

    public void configure(Loan loan) {
        if (loan == null) {
            UiDialogs.showError("Loan details are unavailable.");
            return;
        }
        borrowerLabel.setText("Borrower: " + loan.getBorrowerName());
        bookLabel.setText("Book / copy: " + loan.getBookCopyDisplayName());
        copyLabel.setText("Copy ID: " + loan.getBookCopyId());
        checkoutDateLabel.setText("Checked out: " + loan.getLoanedAt());
        dueDateLabel.setText("Due: " + loan.getDueAt());
        returnDateLabel.setText("Returned: " + (loan.getReturnedAt() == null ? "Not returned" : loan.getReturnedAt()));
        statusLabel.setText("Status: " + UiContext.get().loans.getStatus(loan));
    }

    @FXML
    private void close() {
        UiDialogs.close(borrowerLabel);
    }
}
