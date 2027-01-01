package main.java.library.uis.controllers.books;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class BookDetailsController {
    @FXML private Label titleLabel;
    @FXML private Label authorLabel;
    @FXML private Label isbnLabel;
    @FXML private Label categoryLabel;
    @FXML private Label yearLabel;
    @FXML private Label descriptionLabel;
    @FXML private TableView<BookCopy> copyTable;
    @FXML private TableColumn<BookCopy, Integer> copyIdColumn;
    @FXML private TableColumn<BookCopy, String> barcodeColumn;
    @FXML private TableColumn<BookCopy, String> copyStatusColumn;
    private Book book;

    @FXML
    private void initialize() {
        copyIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        barcodeColumn.setCellValueFactory(new PropertyValueFactory<>("barcode"));
        copyStatusColumn.setCellValueFactory(new PropertyValueFactory<>("displayStatus"));
    }

    public void configure(Book book) {
        if (book == null) {
            UiDialogs.showError("Book details are unavailable.");
            UiDialogs.close(titleLabel);
            return;
        }
        this.book = book;
        titleLabel.setText(book.getTitle());
        authorLabel.setText(book.getAuthor());
        isbnLabel.setText(book.getIsbn() == null ? "-" : book.getIsbn());
        categoryLabel.setText(book.getCategoryName());
        yearLabel.setText(Integer.toString(book.getPublicationYear()));
        descriptionLabel.setText(book.getDescription() == null ? "-" : book.getDescription());
        copyTable.setItems(FXCollections.observableArrayList(book.getCopies()));
    }

    @FXML
    private void viewCopies() {
        if (book != null && UiContext.get().showBookCopiesFor(book)) {
            UiDialogs.close(titleLabel);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(titleLabel);
    }

}
