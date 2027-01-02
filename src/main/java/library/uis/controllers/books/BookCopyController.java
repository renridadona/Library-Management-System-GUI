package main.java.library.uis.controllers.books;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.TableContextMenus;

public class BookCopyController {
    @FXML private Label viewTitleLabel;
    @FXML private VBox bookDetailsPane;
    @FXML private Label titleLabel;
    @FXML private Label authorLabel;
    @FXML private Label isbnLabel;
    @FXML private Label categoryLabel;
    @FXML private Label yearLabel;
    @FXML private Label descriptionLabel;
    @FXML private Label copySummaryLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<BookCopy> copyTable;
    @FXML private TableColumn<BookCopy, Integer> copyIdColumn;
    @FXML private TableColumn<BookCopy, String> bookColumn;
    @FXML private TableColumn<BookCopy, String> barcodeColumn;
    @FXML private TableColumn<BookCopy, String> statusColumn;
    @FXML private Button addButton;
    private List<BookCopy> allCopies = new ArrayList<>();
    private Integer selectedBookId;
    private Book selectedBook;

    @FXML
    private void initialize() {
        copyIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        bookColumn.setCellValueFactory(new PropertyValueFactory<>("title"));
        barcodeColumn.setCellValueFactory(new PropertyValueFactory<>("barcode"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("displayStatus"));
        statusFilter.setItems(FXCollections.observableArrayList(
                "ALL", "AVAILABLE", "BORROWED", "LOST", "DAMAGED", "WITHDRAWN"));
        statusFilter.setValue("ALL");
        boolean canEdit = UiContext.get().isStaffOrAdmin();
        addButton.setVisible(canEdit);
        addButton.setManaged(canEdit);
        bookDetailsPane.setVisible(false);
        bookDetailsPane.setManaged(false);
        TableContextMenus.install(copyTable, copy -> {
            MenuItem update = new MenuItem("Update");
            update.setVisible(canEdit);
            update.setOnAction(event -> editCopy());
            MenuItem withdraw = new MenuItem("Withdraw");
            withdraw.setVisible(canEdit);
            withdraw.setOnAction(event -> withdrawCopy());
            MenuItem delete = new MenuItem("Delete");
            delete.setVisible(canEdit);
            delete.setOnAction(event -> deleteCopy());
            return new ContextMenu(update, withdraw, delete);
        });
        refresh();
    }

    private void refresh() {
        try {
            allCopies = UiContext.get().copies.listAll();
            filter();
        } catch (LibraryException exception) {
            UiDialogs.showError("Book copies could not be loaded.", exception);
        }
    }

    public void configureForBook(Book book) throws LibraryException {
        if (book == null || book.getId() <= 0) {
            throw new IllegalArgumentException("A book with a valid id is required.");
        }
        Book details = UiContext.get().books.findById(book.getId());
        if (details == null) {
            throw new LibraryException("The selected book no longer exists.");
        }
        selectedBook = details;
        selectedBookId = details.getId();
        viewTitleLabel.setText("Copies for " + details.getTitle());
        titleLabel.setText(details.getTitle());
        authorLabel.setText(details.getAuthor() == null ? "-" : details.getAuthor());
        isbnLabel.setText(details.getIsbn() == null ? "-" : details.getIsbn());
        categoryLabel.setText(details.getCategoryName() == null ? "-" : details.getCategoryName());
        yearLabel.setText(Integer.toString(details.getPublicationYear()));
        descriptionLabel.setText(details.getDescription() == null ? "-" : details.getDescription());
        long available = details.getCopies() == null ? 0
                : details.getCopies().stream()
                        .filter(copy -> "AVAILABLE".equals(copy.getDisplayStatus()))
                        .count();
        copySummaryLabel.setText(details.getCopyCount() + " copies, " + available + " available");
        bookDetailsPane.setVisible(true);
        bookDetailsPane.setManaged(true);
        searchField.clear();
        statusFilter.setValue("ALL");
        filter();
    }

    @FXML
    private void filter() {
        List<BookCopy> filtered = UiContext.get().copies.filterCopies(
                allCopies, searchField.getText(), statusFilter.getValue());
        if (selectedBookId != null) {
            filtered = filtered.stream()
                    .filter(copy -> copy.getBookId() == selectedBookId)
                    .toList();
        }
        copyTable.getItems().setAll(filtered);
    }

    @FXML
    private void addCopy() {
        showForm(null);
    }

    @FXML
    private void editCopy() {
        BookCopy selected = copyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book copy first.");
            return;
        }
        try {
            showForm(UiContext.get().copies.findById(selected.getId()));
        } catch (LibraryException exception) {
            UiDialogs.showError("Book copy could not be loaded.", exception);
        }
    }

    private void showForm(BookCopy copy) {
        try {
            UiDialogs.showModal("/library/uis/views/books/BookCopyFormModal.fxml",
                    copy == null ? "Add book copy" : "Update book copy", BookCopyFormController.class,
                    controller -> {
                        if (copy == null && selectedBook != null) {
                            controller.configureForBook(selectedBook);
                        } else {
                            controller.configure(copy);
                        }
                    });
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The book-copy form could not be opened.", exception);
        }
    }

    private void withdrawCopy() {
        BookCopy selected = copyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book copy first.");
            return;
        }
        if (selected.getStatus() == CopyStatus.WITHDRAWN) {
            UiDialogs.showInformation("This copy has already been withdrawn.");
            return;
        }
        if (!UiDialogs.confirm("Withdraw copy",
                "Remove copy " + selected.getId() + " from circulation?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            BookCopy updates = context.copies.findById(selected.getId());
            if (updates == null) {
                UiDialogs.showInformation("The selected copy no longer exists.");
                refresh();
                return;
            }
            updates.setStatus(CopyStatus.WITHDRAWN);
            context.copies.updateCopy(context.getCurrentUser().getId(), updates);
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Book copy could not be withdrawn.", exception);
        }
    }

    private void deleteCopy() {
        BookCopy selected = copyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a book copy first.");
            return;
        }
        if (!UiDialogs.confirm("Delete copy",
                "Permanently delete copy " + selected.getId() + "?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.copies.deleteCopy(context.getCurrentUser().getId(), selected.getId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Book copy could not be deleted.", exception);
        }
    }
}
