package main.java.library.uis.controllers.loans;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.Loan;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class BorrowingHistoryController {
    @FXML private Label borrowerLabel;
    @FXML private TextField searchField;
    @FXML private TableView<Loan> historyTable;
    @FXML private TableColumn<Loan, String> bookColumn;
    @FXML private TableColumn<Loan, ?> checkoutColumn;
    @FXML private TableColumn<Loan, ?> dueColumn;
    @FXML private TableColumn<Loan, ?> returnedColumn;
    @FXML private TableColumn<Loan, String> statusColumn;
    @FXML private TableColumn<Loan, String> fineAmountColumn;
    @FXML private TableColumn<Loan, String> fineStatusColumn;
    @FXML private TableColumn<Loan, String> paymentMethodColumn;
    private final Map<Integer, Fine> finesByLoan = new HashMap<>();
    private List<Loan> allHistory = new ArrayList<>();

    @FXML
    private void initialize() {
        bookColumn.setCellValueFactory(new PropertyValueFactory<>("bookCopyDisplayName"));
        checkoutColumn.setCellValueFactory(new PropertyValueFactory<>("loanedAt"));
        dueColumn.setCellValueFactory(new PropertyValueFactory<>("dueAt"));
        returnedColumn.setCellValueFactory(new PropertyValueFactory<>("returnedAt"));
        statusColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                UiContext.get().loans.getStatus(cell.getValue()).toString()));
        fineAmountColumn.setCellValueFactory(cell -> {
            Fine fine = finesByLoan.get(cell.getValue().getId());
            return new ReadOnlyStringWrapper(fine == null ? "-" : "$" + fine.getAmount().toPlainString());
        });
        fineStatusColumn.setCellValueFactory(cell -> {
            Fine fine = finesByLoan.get(cell.getValue().getId());
            return new ReadOnlyStringWrapper(fine == null ? "-" : fine.getStatus().toString());
        });
        paymentMethodColumn.setCellValueFactory(cell -> {
            Fine fine = finesByLoan.get(cell.getValue().getId());
            return new ReadOnlyStringWrapper(fine == null || fine.getPaymentMethod() == null
                    ? "-"
                    : fine.getPaymentMethod().toString());
        });
        TableContextMenus.install(historyTable, loan -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showDetails());
            return new ContextMenu(details);
        });
        loadHistory();
    }

    private void loadHistory() {
        UiContext context = UiContext.get();
        int borrowerId = context.getBorrowingHistoryUserId();
        try {
            var user = context.users.findAccountById(borrowerId);
            if (user == null) {
                UiDialogs.showInformation("The borrower account could not be found.");
                return;
            }
            borrowerLabel.setText("History for " + user.getFirstName() + " " + user.getLastName());
            for (Fine fine : context.fines.listByBorrowerId(context.getCurrentUser().getId(), borrowerId)) {
                finesByLoan.put(fine.getLoanId(), fine);
            }
            allHistory = context.loans.listByBorrowerId(context.getCurrentUser().getId(), borrowerId);
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Borrowing history could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        historyTable.getItems().setAll(allHistory.stream()
                .filter(loan -> query.isEmpty()
                        || contains(loan.getBookCopyDisplayName(), query)
                        || contains(loan.getBookAuthor(), query))
                .toList());
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @FXML
    private void showDetails() {
        Loan selected = historyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a loan first.");
            return;
        }
        try {
            UiDialogs.showModal("/library/uis/views/loans/LoanDetailsModal.fxml",
                    "Loan details", LoanDetailsController.class,
                    controller -> controller.configure(selected));
        } catch (java.io.IOException exception) {
            UiDialogs.showError("Loan details could not be opened.", exception);
        }
    }
}
