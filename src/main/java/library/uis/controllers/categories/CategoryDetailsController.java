package main.java.library.uis.controllers.categories;

import javafx.collections.FXCollections;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.Category;
import main.java.library.uis.TableContextMenus;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class CategoryDetailsController {
    @FXML private Label nameLabel;
    @FXML private Label descriptionLabel;
    @FXML private TableView<Book> bookTable;
    @FXML private TableColumn<Book, Integer> idColumn;
    @FXML private TableColumn<Book, String> titleColumn;
    @FXML private TableColumn<Book, String> authorColumn;
    @FXML private TableColumn<Book, Integer> yearColumn;
    @FXML private TableColumn<Book, String> categoryColumn;
    @FXML private TableColumn<Book, String> isbnColumn;
    private String categoryName;

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        titleColumn.setCellValueFactory(new PropertyValueFactory<>("title"));
        authorColumn.setCellValueFactory(new PropertyValueFactory<>("author"));
        yearColumn.setCellValueFactory(new PropertyValueFactory<>("publicationYear"));
        categoryColumn.setCellValueFactory(book ->
                new ReadOnlyStringWrapper(categoryName == null ? "-" : categoryName));
        isbnColumn.setCellValueFactory(new PropertyValueFactory<>("isbn"));
        TableContextMenus.install(bookTable, book -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showBookCopies());
            return new ContextMenu(details);
        });
    }

    public void configure(Category category) {
        if (category == null) {
            UiDialogs.showError("Category details are unavailable.");
            return;
        }
        categoryName = category.getName();
        nameLabel.setText(category.getName());
        descriptionLabel.setText(category.getDescription() == null ? "-" : category.getDescription());
        bookTable.setItems(FXCollections.observableArrayList(category.getBooks()));
    }

    private void showBookCopies() {
        Book selected = bookTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (UiContext.get().showBookCopiesFor(selected)) {
            UiDialogs.close(nameLabel);
        }
    }

    @FXML
    private void close() {
        UiDialogs.close(nameLabel);
    }

}
