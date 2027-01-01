package main.java.library.uis.controllers.loans.fines;

import java.math.BigDecimal;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.loans.Fine;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class FineAdjustmentFormController {
    @FXML private Label fineAmountLabel;
    @FXML private TextField newAmountField;
    @FXML private TextArea reasonArea;
    private Fine fine;

    public void configure(Fine fine) {
        this.fine = fine;
        fineAmountLabel.setText("Current amount: $" + fine.getAmount());
        newAmountField.setText(fine.getAmount().toPlainString());
    }

    @FXML
    private void save() {
        try {
            BigDecimal amount = new BigDecimal(newAmountField.getText().trim());
            UiContext context = UiContext.get();
            context.fines.adjustAmount(context.getCurrentUser().getId(), fine.getId(),
                    amount, reasonArea.getText());
            UiDialogs.close(newAmountField);
        } catch (NumberFormatException exception) {
            UiDialogs.showError("Enter a valid nonnegative amount.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Fine could not be adjusted.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(newAmountField);
    }

}
