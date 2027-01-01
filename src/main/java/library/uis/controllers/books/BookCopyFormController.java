package main.java.library.uis.controllers.books;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.ComboBoxListCell;
import javafx.util.StringConverter;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class BookCopyFormController {
    @FXML private TextField barcodeField;
    @FXML private ComboBox<Book> bookComboBox;
    @FXML private ComboBox<CopyStatus> statusComboBox;
    private BookCopy existingCopy;

    @FXML
    private void initialize() {
        try {
            bookComboBox.setItems(FXCollections.observableArrayList(UiContext.get().books.listAll()));
            bookComboBox.setConverter(new StringConverter<>() {
                @Override public String toString(Book book) {
                    return book == null ? "" : book.getTitle() + " (ID " + book.getId() + ")";
                }
                @Override public Book fromString(String value) {
                    return bookComboBox.getItems().stream()
                            .filter(book -> toString(book).equals(value)).findFirst().orElse(null);
                }
            });
            bookComboBox.setCellFactory(ComboBoxListCell.forListView(bookComboBox.getConverter()));
            statusComboBox.setItems(FXCollections.observableArrayList(CopyStatus.values()));
        } catch (LibraryException exception) {
            UiDialogs.showError("Books could not be loaded for the copy form.", exception);
        }
    }

    public void configure(BookCopy copy) {
        existingCopy = copy;
        if (copy == null) {
            statusComboBox.setValue(CopyStatus.INCIRCULATION);
            statusComboBox.setDisable(true);
            return;
        }
        barcodeField.setText(copy.getBarcode());
        statusComboBox.setValue(copy.getStatus());
        bookComboBox.getItems().stream().filter(book -> book.getId() == copy.getBookId())
                .findFirst().ifPresent(bookComboBox::setValue);
        bookComboBox.setDisable(true);
    }

    public void configureForBook(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("A book is required.");
        }
        configure(null);
        bookComboBox.getItems().stream()
                .filter(item -> item.getId() == book.getId())
                .findFirst()
                .ifPresent(bookComboBox::setValue);
        bookComboBox.setDisable(true);
    }

    @FXML
    private void save() {
        try {
            if (bookComboBox.getValue() == null) {
                throw new IllegalArgumentException("Select a book.");
            }
            BookCopy copy = new BookCopy();
            if (existingCopy != null) {
                copy.setId(existingCopy.getId());
            }
            copy.setBookId(bookComboBox.getValue().getId());
            copy.setBarcode(barcodeField.getText());
            copy.setStatus(statusComboBox.getValue());
            UiContext context = UiContext.get();
            if (existingCopy == null) {
                context.copies.createCopy(context.getCurrentUser().getId(), copy);
            } else {
                context.copies.updateCopy(context.getCurrentUser().getId(), copy);
            }
            UiDialogs.close(barcodeField);
        } catch (IllegalArgumentException exception) {
            UiDialogs.showError(exception.getMessage());
        } catch (LibraryException exception) {
            UiDialogs.showError("Book copy could not be saved.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(barcodeField);
    }

}
