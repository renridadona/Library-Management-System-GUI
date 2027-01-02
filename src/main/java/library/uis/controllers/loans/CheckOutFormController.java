package main.java.library.uis.controllers.loans;

import java.math.BigDecimal;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.ComboBoxListCell;
import javafx.util.StringConverter;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.users.Member;
import main.java.library.models.users.User;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class CheckOutFormController {
    @FXML private ComboBox<User> borrowerComboBox;
    @FXML private ComboBox<BookCopy> copyComboBox;
    @FXML private TextField fineRateField;

    @FXML
    private void initialize() {
        try {
            borrowerComboBox.setItems(FXCollections.observableArrayList(UiContext.get().users.listAll()));
            StringConverter<User> userConverter = new StringConverter<>() {
                @Override public String toString(User user) {
                    return user == null ? "" : user.getFirstName() + " "
                            + user.getLastName() + " (#" + user.getId() + ") " + user.getRole();
                }
                @Override public User fromString(String value) {
                    return borrowerComboBox.getItems().stream()
                            .filter(user -> toString(user).equals(value)).findFirst().orElse(null);
                }
            };
            borrowerComboBox.setConverter(userConverter);
            borrowerComboBox.setCellFactory(ComboBoxListCell.forListView(userConverter));

            var available = UiContext.get().copies.listAll().stream()
                    .filter(copy -> copy.getDisplayStatus().equalsIgnoreCase("AVAILABLE")).toList();
            copyComboBox.setItems(FXCollections.observableArrayList(available));
            StringConverter<BookCopy> copyConverter = new StringConverter<>() {
                @Override public String toString(BookCopy copy) {
                    return copy == null ? "" : copy.getTitle() + " / " + copy.getBarcode();
                }
                @Override public BookCopy fromString(String value) {
                    return copyComboBox.getItems().stream()
                            .filter(copy -> toString(copy).equals(value)).findFirst().orElse(null);
                }
            };
            copyComboBox.setConverter(copyConverter);
            copyComboBox.setCellFactory(ComboBoxListCell.forListView(copyConverter));
        } catch (LibraryException exception) {
            UiDialogs.showError("Borrowers and available copies could not be loaded.", exception);
        }
    }

    @FXML
    private void save() {
        if (borrowerComboBox.getValue() == null || copyComboBox.getValue() == null) {
            UiDialogs.showError("Select both a borrower and an available copy.");
            return;
        }
        try {
            UiContext context = UiContext.get();
            String fineRateValue = fineRateField.getText().trim();
            if (fineRateValue.isEmpty()) {
                context.loans.checkOutBook(context.getCurrentUser().getId(),
                        borrowerComboBox.getValue().getId(), copyComboBox.getValue().getId());
            } else {
                BigDecimal fineRate = new BigDecimal(fineRateValue);
                context.loans.checkOutBook(context.getCurrentUser().getId(),
                        borrowerComboBox.getValue().getId(), copyComboBox.getValue().getId(), fineRate);
            }
            UiDialogs.close(borrowerComboBox);
        } catch (NumberFormatException exception) {
            UiDialogs.showError("Fine rate must be a valid amount.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Book could not be checked out.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(borrowerComboBox);
    }
}
