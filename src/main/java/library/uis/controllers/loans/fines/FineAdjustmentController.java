package main.java.library.uis.controllers.loans.fines;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.ComboBoxListCell;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.StringConverter;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineAdjustment;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class FineAdjustmentController {
    @FXML private ComboBox<Fine> fineComboBox;
    @FXML private TableView<FineAdjustment> adjustmentTable;
    @FXML private TableColumn<FineAdjustment, Integer> idColumn;
    @FXML private TableColumn<FineAdjustment, String> fineDisplayColumn;
    @FXML private TableColumn<FineAdjustment, ?> previousAmountColumn;
    @FXML private TableColumn<FineAdjustment, ?> amountColumn;
    @FXML private TableColumn<FineAdjustment, String> reasonColumn;
    @FXML private TableColumn<FineAdjustment, String> staffColumn;
    @FXML private TableColumn<FineAdjustment, ?> dateColumn;

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        fineDisplayColumn.setCellValueFactory(new PropertyValueFactory<>("fineDisplayName"));
        previousAmountColumn.setCellValueFactory(new PropertyValueFactory<>("previousAmount"));
        amountColumn.setCellValueFactory(new PropertyValueFactory<>("newAmount"));
        reasonColumn.setCellValueFactory(new PropertyValueFactory<>("reason"));
        staffColumn.setCellValueFactory(new PropertyValueFactory<>("adjustedByStaffName"));
        dateColumn.setCellValueFactory(new PropertyValueFactory<>("adjustedAt"));
        try {
            UiContext context = UiContext.get();
            fineComboBox.setItems(FXCollections.observableArrayList(context.fines.listAll()));
            StringConverter<Fine> converter = new StringConverter<>() {
                @Override public String toString(Fine fine) {
                    return fine == null ? "" : "Fine " + fine.getId() + " - " + fine.getLoanDisplayName();
                }
                @Override public Fine fromString(String value) {
                    return fineComboBox.getItems().stream()
                            .filter(fine -> toString(fine).equals(value)).findFirst().orElse(null);
                }
            };
            fineComboBox.setConverter(converter);
            fineComboBox.setCellFactory(ComboBoxListCell.forListView(converter));
            Integer fineId = context.consumeFineAdjustmentHistoryId();
            if (fineId != null) {
                fineComboBox.getItems().stream()
                        .filter(fine -> fine.getId() == fineId)
                        .findFirst()
                        .ifPresent(fine -> {
                            fineComboBox.setValue(fine);
                            loadHistory();
                        });
            }
        } catch (LibraryException exception) {
            UiDialogs.showError("Fine records could not be loaded.", exception);
        }
    }

    @FXML
    private void loadHistory() {
        Fine fine = fineComboBox.getValue();
        if (fine == null) {
            UiDialogs.showInformation("Select a fine first.");
            return;
        }
        try {
            UiContext context = UiContext.get();
            adjustmentTable.getItems().setAll(
                    context.fines.getAdjustmentHistory(context.getCurrentUser().getId(), fine.getId()));
        } catch (LibraryException exception) {
            UiDialogs.showError("Adjustment history could not be loaded.", exception);
        }
    }
}
