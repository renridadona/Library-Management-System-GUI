package main.java.library.uis.controllers.books;

import java.util.List;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.TableContextMenus;

public class BookController {
    @FXML private TextField searchField;
    @FXML private TableView<Book> bookTable;
    @FXML private TableColumn<Book, Integer> idColumn;
    @FXML private TableColumn<Book, String> titleColumn;
    @FXML private TableColumn<Book, String> authorColumn;
    @FXML private TableColumn<Book, Integer> yearColumn;
    @FXML private TableColumn<Book, String> isbnColumn;
    @FXML private TableColumn<Book, String> categoryColumn;
    @FXML private Button addButton;

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        titleColumn.setCellValueFactory(new PropertyValueFactory<>("title"));
        authorColumn.setCellValueFactory(new PropertyValueFactory<>("author"));
        yearColumn.setCellValueFactory(new PropertyValueFactory<>("publicationYear"));
        isbnColumn.setCellValueFactory(new PropertyValueFactory<>("isbn"));
        categoryColumn.setCellValueFactory(new PropertyValueFactory<>("categoryName"));
        boolean canEdit = UiContext.get().isStaffOrAdmin();
        addButton.setVisible(canEdit);
        addButton.setManaged(canEdit);
        TableContextMenus.install(bookTable, book -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showDetails());
            MenuItem edit = new MenuItem("Edit");
            edit.setVisible(canEdit);
            edit.setOnAction(event -> editBook());
            MenuItem delete = new MenuItem("Delete");
            delete.setVisible(canEdit);
            delete.setOnAction(event -> deleteBook());
            return new ContextMenu(details, edit, delete);
        });
        refresh();
    }

    private void refresh() {
        try {
            bookTable.getItems().setAll(UiContext.get().books.listAll());
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Books could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim();
        try {
            List<Book> results = query.isEmpty()
                    ? UiContext.get().books.listAll()
                    : UiContext.get().books.findByNameOrAuthor(query);
            bookTable.getItems().setAll(results);
        } catch (LibraryException exception) {
            UiDialogs.showError("Books could not be searched.", exception);
        }
    }

    @FXML
    private void createBook() {
        showForm(null);
    }

    @FXML
    private void editBook() {
        Book selected = bookTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book first.");
            return;
        }
        showForm(selected);
    }

    private void showForm(Book book) {
        try {
            UiDialogs.showModal("/library/uis/views/books/BookFormModal.fxml",
                    book == null ? "Add book" : "Edit book", BookFormController.class,
                    controller -> controller.configure(book));
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The book form could not be opened.", exception);
        }
    }

    @FXML
    private void showDetails() {
        Book selected = bookTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book first.");
            return;
        }
        UiContext context = UiContext.get();
        if (context.isStaffOrAdmin()) {
            context.showBookCopiesFor(selected);
            return;
        }
        try {
            Book details = context.books.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/books/BookDetailsModal.fxml", "Book details",
                    BookDetailsController.class, controller -> controller.configure(details));
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Book details could not be opened.", exception);
        }
    }

    @FXML
    private void deleteBook() {
        Book selected = bookTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book first.");
            return;
        }
        if (!UiDialogs.confirm("Delete book", "Delete \"" + selected.getTitle() + "\"?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.books.deleteBook(context.getCurrentUser().getId(), selected.getId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Book could not be deleted.", exception);
        }
    }

}
