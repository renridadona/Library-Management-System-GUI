package main.java.library.uis.controllers.loans.fines;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineStatus;
import main.java.library.models.loans.PaymentMethod;
import main.java.library.services.FineService;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class FineController {

    @FXML
    private TableView<Fine> fineTable;
    @FXML
    private TextField searchField;
    @FXML
    private TableColumn<Fine, Integer> fineIdColumn;
    @FXML
    private TableColumn<Fine, String> loanColumn;
    @FXML
    private TableColumn<Fine, Integer> daysOverdueColumn;
    @FXML
    private TableColumn<Fine, BigDecimal> amountColumn;
    @FXML
    private TableColumn<Fine, FineStatus> statusColumn;
    @FXML
    private TableColumn<Fine, PaymentMethod> paymentMethodColumn;
    @FXML
    private TableColumn<Fine, String> paidByColumn;

    private FineService fineService;
    private int actorUserId;
    private List<Fine> allFines = new ArrayList<>();

    @FXML
    private void initialize() {
        UiContext context = UiContext.get();
        fineService = context.fines;
        actorUserId = context.getCurrentUser().getId();
        boolean canManage = context.isStaffOrAdmin();
        fineIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        loanColumn.setCellValueFactory(new PropertyValueFactory<>("loanDisplayName"));
        daysOverdueColumn.setCellValueFactory(new PropertyValueFactory<>("daysOverdue"));
        amountColumn.setCellValueFactory(new PropertyValueFactory<>("amount"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
        paymentMethodColumn.setCellValueFactory(new PropertyValueFactory<>("paymentMethod"));
        paymentMethodColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(PaymentMethod method, boolean empty) {
                super.updateItem(method, empty);
                setText(empty ? null : method == null ? "Unpaid" : method.toString());
            }
        });
        paidByColumn.setCellValueFactory(new PropertyValueFactory<>("paidByStaffName"));
        TableContextMenus.install(fineTable, fine -> {
            if (!canManage) {
                return null;
            }
            MenuItem history = new MenuItem("Adjustment History");
            history.setOnAction(event -> showAdjustmentHistory());
            MenuItem update = new MenuItem("Update Fine");
            update.setOnAction(event -> updateSelectedFine());
            MenuItem override = new MenuItem("Override Amount");
            override.setDisable(fine.getStatus() != FineStatus.UNPAID);
            override.setOnAction(event -> adjustFine());
            MenuItem paid = new MenuItem("Mark Paid");
            paid.setDisable(fine.getStatus() != FineStatus.UNPAID);
            paid.setOnAction(event -> markSelectedAsPaid());
            return new ContextMenu(history, update, override, paid);
        });
        refreshFines();
    }

    public void configure(FineService service, int actingUserId, List<Fine> fines) {
        if (service == null || actingUserId <= 0 || fines == null) {
            throw new IllegalArgumentException("A fine service, active user id, and fine list are required.");
        }
        fineService = service;
        actorUserId = actingUserId;
        allFines = new ArrayList<>(fines);
        search();
    }

    private void refreshFines() {
        try {
            allFines = fineService.listAll();
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Fines could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim();
        fineTable.getItems().setAll(allFines.stream()
                .filter(fine -> query.isEmpty() || Integer.toString(fine.getId()).contains(query))
                .toList());
    }

    @FXML
    private void markSelectedAsPaid() {
        Fine selectedFine = fineTable.getSelectionModel().getSelectedItem();
        if (selectedFine == null) {
            showAlert(Alert.AlertType.WARNING, "Select a fine before recording payment.");
            return;
        }
        if (fineService == null || actorUserId <= 0) {
            showAlert(Alert.AlertType.ERROR, "Fine payment is not available until the screen is configured.");
            return;
        }

        try {
            PaymentMethod paymentMethod = FinePaymentMethodController.showAndWait(
                    fineTable.getScene().getWindow());
            if (paymentMethod == null) {
                return;
            }
            Fine paidFine = fineService.markPaid(actorUserId, selectedFine.getId(), paymentMethod);
            int row = fineTable.getItems().indexOf(selectedFine);
            if (row >= 0) {
                fineTable.getItems().set(row, paidFine);
            }
            allFines.replaceAll(fine -> fine.getId() == paidFine.getId() ? paidFine : fine);
        } catch (IOException exception) {
            showAlert(Alert.AlertType.ERROR, "The payment method dialog could not be opened: "
                    + exception.getMessage());
        } catch (LibraryException exception) {
            showAlert(Alert.AlertType.ERROR, exception.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.initOwner(fineTable.getScene().getWindow());
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    @FXML
    private void showDetails() {
        Fine fine = fineTable.getSelectionModel().getSelectedItem();
        if (fine == null) {
            showAlert(Alert.AlertType.INFORMATION, "Select a fine first.");
            return;
        }
        showAlert(Alert.AlertType.INFORMATION,
                "Fine " + fine.getId() + "\nLoan: " + fine.getLoanDisplayName()
                        + "\nAmount: $" + fine.getAmount()
                        + "\nStatus: " + fine.getStatus()
                        + "\nPayment method: "
                        + (fine.getPaymentMethod() == null ? "-" : fine.getPaymentMethod())
                        + "\nPaid by: " + (fine.getPaidByStaffName() == null ? "-" : fine.getPaidByStaffName()));
    }

    @FXML
    private void adjustFine() {
        Fine fine = fineTable.getSelectionModel().getSelectedItem();
        if (fine == null) {
            showAlert(Alert.AlertType.INFORMATION, "Select a fine first.");
            return;
        }
        if (fine.getStatus() != main.java.library.models.loans.FineStatus.UNPAID) {
            showAlert(Alert.AlertType.WARNING, "Only unpaid fines can be adjusted.");
            return;
        }
        try {
            UiDialogs.showModal("/library/uis/views/loans/fines/FineAdjustmentFormModal.fxml",
                    "Adjust fine", FineAdjustmentFormController.class,
                    controller -> controller.configure(fine));
            allFines = fineService.listAll();
            search();
        } catch (IOException exception) {
            UiDialogs.showError("The fine-adjustment form could not be opened.", exception);
        } catch (LibraryException exception) {
            UiDialogs.showError("Fines could not be refreshed.", exception);
        }
    }

    @FXML
    private void showAdjustmentHistory() {
        Fine selected = fineTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiContext.get().showPage("/library/uis/views/loans/fines/FineAdjustmentView.fxml");
            return;
        }
        UiContext.get().showFineAdjustmentHistory(selected.getId());
    }

    @FXML
    private void scanOverdueFines() {
        try {
            allFines = fineService.calculateAllOverdue(actorUserId);
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Overdue fines could not be calculated.", exception);
        }
    }

    @FXML
    private void calculateFineForLoan() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Calculate fine");
        dialog.setHeaderText(null);
        dialog.setContentText("Loan ID:");
        dialog.showAndWait().ifPresent(value -> {
            try {
                int loanId = Integer.parseInt(value.trim());
                Fine fine = fineService.calculateForLoan(actorUserId, loanId);
                if (fine == null) {
                    UiDialogs.showInformation("No overdue fine is due for that loan.");
                }
                allFines = fineService.listAll();
                search();
            } catch (NumberFormatException exception) {
                UiDialogs.showError("Loan ID must be a whole number.");
            } catch (LibraryException exception) {
                UiDialogs.showError("Fine could not be calculated.", exception);
            }
        });
    }

    private void updateSelectedFine() {
        Fine selected = fineTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a fine first.");
            return;
        }
        try {
            fineService.calculateForLoan(actorUserId, selected.getLoanId());
            allFines = fineService.listAll();
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Fine could not be updated.", exception);
        }
    }
}
