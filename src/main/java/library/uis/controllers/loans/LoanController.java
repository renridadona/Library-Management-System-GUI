package main.java.library.uis.controllers.loans;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Loan;
import main.java.library.models.loans.LoanStatus;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class LoanController {
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<Loan> loanTable;
    @FXML private TableColumn<Loan, Integer> idColumn;
    @FXML private TableColumn<Loan, String> borrowerColumn;
    @FXML private TableColumn<Loan, String> bookColumn;
    @FXML private TableColumn<Loan, ?> dueColumn;
    @FXML private TableColumn<Loan, String> statusColumn;
    @FXML private TableColumn<Loan, ?> returnedColumn;
    @FXML private TableColumn<Loan, ?> fineRateColumn;
    private List<Loan> allLoans = new ArrayList<>();

    @FXML
    private void initialize() {
        List<String> statuses = new ArrayList<>();
        statuses.add("ALL");
        for (LoanStatus status : LoanStatus.values()) {
            statuses.add(status.toString());
        }
        statusFilter.setItems(FXCollections.observableArrayList(statuses));
        statusFilter.setValue("ALL");
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        borrowerColumn.setCellValueFactory(new PropertyValueFactory<>("borrowerName"));
        bookColumn.setCellValueFactory(new PropertyValueFactory<>("bookCopyDisplayName"));
        dueColumn.setCellValueFactory(new PropertyValueFactory<>("dueAt"));
        statusColumn.setCellValueFactory(cell ->
                new javafx.beans.property.ReadOnlyStringWrapper(
                        UiContext.get().loans.getStatus(cell.getValue()).toString()));
        returnedColumn.setCellValueFactory(new PropertyValueFactory<>("returnedAt"));
        fineRateColumn.setCellValueFactory(new PropertyValueFactory<>("fineRatePerDay"));
        boolean canManage = UiContext.get().isStaffOrAdmin();
        TableContextMenus.install(loanTable, loan -> {
            MenuItem details = new MenuItem("Details");
            details.setVisible(canManage);
            details.setOnAction(event -> showDetails());
            MenuItem returnLoan = new MenuItem("Return");
            returnLoan.setVisible(canManage);
            returnLoan.setOnAction(event -> returnSelected());
            return new ContextMenu(details, returnLoan);
        });
        refresh();
    }

    private void refresh() {
        try {
            UiContext context = UiContext.get();
            allLoans = context.isStaffOrAdmin()
                    ? context.loans.listAll()
                    : context.loans.listByBorrowerId(
                            context.getCurrentUser().getId(), context.getCurrentUser().getId());
            filterByStatus();
        } catch (LibraryException exception) {
            UiDialogs.showError("Loans could not be loaded.", exception);
        }
    }

    @FXML
    private void filterByStatus() {
        String filter = statusFilter.getValue();
        loanTable.getItems().setAll(allLoans.stream()
                .filter(loan -> filter == null || filter.equals("ALL")
                        || UiContext.get().loans.getStatus(loan).toString().equals(filter))
                .toList());
    }

    @FXML
    private void checkOut() {
        try {
            UiDialogs.showModal("/library/uis/views/loans/CheckOutFormModal.fxml",
                    "Check out a book", CheckOutFormController.class, controller -> {
                    });
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The checkout form could not be opened.", exception);
        }
    }

    @FXML
    private void returnSelected() {
        Loan selected = loanTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a loan first.");
            return;
        }
        if (!UiDialogs.confirm("Return book", "Record the return for loan " + selected.getId() + "?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.loans.returnBook(context.getCurrentUser().getId(), selected.getId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Book could not be returned.", exception);
        }
    }

    @FXML
    private void showDetails() {
        Loan selected = loanTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a loan first.");
            return;
        }
        try {
            Loan details = UiContext.get().loans.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/loans/LoanDetailsModal.fxml",
                    "Loan details", LoanDetailsController.class,
                    controller -> controller.configure(details));
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Loan details could not be opened.", exception);
        }
    }
}
