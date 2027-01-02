package main.java.library.uis.controllers.loans;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.Loan;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class LoanDetailsController {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private TextField idField;
    @FXML private TextField borrowerField;
    @FXML private TextField fineRateField;
    @FXML private TextField bookTitleField;
    @FXML private TextField barcodeField;
    @FXML private TextField copyIdField;
    @FXML private TextField loanedByField;
    @FXML private TextField receivedByField;
    @FXML private TextField loanedAtField;
    @FXML private TextField dueAtField;
    @FXML private TextField returnedAtField;
    @FXML private TextField statusField;
    @FXML private Label fineSectionLabel;
    @FXML private Label noFinesLabel;
    @FXML private TableView<Fine> fineTable;
    @FXML private TableColumn<Fine, Integer> fineIdColumn;
    @FXML private TableColumn<Fine, String> fineStatusColumn;
    @FXML private TableColumn<Fine, String> fineAmountColumn;
    @FXML private TableColumn<Fine, Integer> fineDaysColumn;
    @FXML private TableColumn<Fine, String> fineRateColumn;
    @FXML private TableColumn<Fine, String> fineIssuedAtColumn;
    @FXML private TableColumn<Fine, String> finePaidAtColumn;
    @FXML private TableColumn<Fine, String> finePaymentMethodColumn;
    @FXML private TableColumn<Fine, String> finePaidByColumn;

    @FXML
    private void initialize() {
        fineSectionLabel.setVisible(false);
        fineSectionLabel.setManaged(false);
        noFinesLabel.setVisible(false);
        noFinesLabel.setManaged(false);
        fineTable.setVisible(false);
        fineTable.setManaged(false);

        fineIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        fineStatusColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getStatus().toString()));
        fineAmountColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getAmount().toPlainString()));
        fineDaysColumn.setCellValueFactory(new PropertyValueFactory<>("daysOverdue"));
        fineRateColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getFineRate().toPlainString()));
        fineIssuedAtColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(formatDateTime(cell.getValue().getIssuedAt())));
        finePaidAtColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(formatDateTime(cell.getValue().getPaidAt())));
        finePaymentMethodColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getPaymentMethod() == null ? "-" : cell.getValue().getPaymentMethod().toString()));
        finePaidByColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(formatStaff(
                cell.getValue().getPaidByStaffId(), cell.getValue().getPaidByStaffName())));
    }

    public void configure(Loan loan) {
        if (loan == null) {
            UiDialogs.showError("Loan details are unavailable.");
            return;
        }

        idField.setText(Integer.toString(loan.getId()));
        borrowerField.setText(loan.getBorrowerId() + " - " + valueOrDash(loan.getBorrowerName()));
        fineRateField.setText(loan.getFineRatePerDay() == null ? "-" : loan.getFineRatePerDay().toPlainString());
        bookTitleField.setText(valueOrDash(loan.getBookTitle()));
        barcodeField.setText(valueOrDash(loan.getBarcode()));
        copyIdField.setText(Integer.toString(loan.getBookCopyId()));
        loanedByField.setText(formatStaff(loan.getLoanedByStaffId(), loan.getLoanedByStaffName()));
        receivedByField.setText(loan.getReceivedByStaffId() == null ? "-"
                : formatStaff(loan.getReceivedByStaffId(), loan.getReceivedByStaffName()));
        loanedAtField.setText(formatDateTime(loan.getLoanedAt()));
        dueAtField.setText(formatDateTime(loan.getDueAt()));
        returnedAtField.setText(formatDateTime(loan.getReturnedAt()));
        statusField.setText(UiContext.get().loans.getStatus(loan).toString());

        try {
            var fines = UiContext.get().fines.listByLoanId(UiContext.get().getCurrentUser().getId(), loan.getId());
            fineTable.getItems().setAll(fines);
            boolean hasFines = !fines.isEmpty();
            fineSectionLabel.setVisible(true);
            fineSectionLabel.setManaged(true);
            fineTable.setVisible(hasFines);
            fineTable.setManaged(hasFines);
            noFinesLabel.setVisible(!hasFines);
            noFinesLabel.setManaged(!hasFines);
        } catch (LibraryException exception) {
            UiDialogs.showError("Fine details could not be loaded.", exception);
        }
    }

    private String formatStaff(Integer staffId, String name) {
        return staffId == null ? "-" : staffId + " - " + valueOrDash(name);
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "-" : DATE_TIME_FORMAT.format(value);
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    @FXML
    private void close() {
        UiDialogs.close(idField);
    }
}
