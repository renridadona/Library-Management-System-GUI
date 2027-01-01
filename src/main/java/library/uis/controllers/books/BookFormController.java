package main.java.library.uis.controllers.books;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.ComboBoxListCell;
import javafx.util.StringConverter;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.Category;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class BookFormController {
    @FXML private TextField titleField;
    @FXML private TextField authorField;
    @FXML private TextField isbnField;
    @FXML private TextField publicationYearField;
    @FXML private TextArea descriptionArea;
    @FXML private ComboBox<Category> categoryComboBox;
    private Book existingBook;

    public void configure(Book book) {
        existingBook = book;
        try {
            categoryComboBox.setItems(FXCollections.observableArrayList(UiContext.get().categories.listAll()));
            categoryComboBox.setConverter(new StringConverter<>() {
                @Override public String toString(Category category) {
                    return category == null ? "" : category.getName();
                }
                @Override public Category fromString(String value) {
                    return categoryComboBox.getItems().stream()
                            .filter(category -> category.getName().equals(value)).findFirst().orElse(null);
                }
            });
            categoryComboBox.setCellFactory(
                    javafx.scene.control.cell.ComboBoxListCell.forListView(categoryComboBox.getConverter()));
            categoryComboBox.setButtonCell(
                    new javafx.scene.control.ListCell<>() {
                        @Override
                        protected void updateItem(Category category, boolean empty) {
                            super.updateItem(category, empty);
                            setText(empty || category == null ? "" : category.getName());
                        }
                    });
            if (book != null) {
                titleField.setText(book.getTitle());
                authorField.setText(book.getAuthor());
                isbnField.setText(book.getIsbn());
                publicationYearField.setText(Integer.toString(book.getPublicationYear()));
                descriptionArea.setText(book.getDescription());
                categoryComboBox.getItems().stream()
                        .filter(category -> category.getId() == book.getCategoryId())
                        .findFirst().ifPresent(categoryComboBox::setValue);
            }
        } catch (LibraryException exception) {
            UiDialogs.showError("Categories could not be loaded.", exception);
        }
    }

    @FXML
    private void save() {
        try {
            Book book = new Book();
            if (existingBook != null) {
                book.setId(existingBook.getId());
            }
            book.setTitle(titleField.getText());
            book.setAuthor(authorField.getText());
            book.setIsbn(isbnField.getText());
            book.setDescription(descriptionArea.getText());
            book.setCategoryId(categoryComboBox.getValue() == null ? 0 : categoryComboBox.getValue().getId());
            book.setPublicationYear(Integer.parseInt(publicationYearField.getText().trim()));
            UiContext context = UiContext.get();
            if (existingBook == null) {
                context.books.createBook(context.getCurrentUser().getId(), book);
            } else {
                context.books.updateBook(context.getCurrentUser().getId(), book);
            }
            UiDialogs.close(titleField);
        } catch (NumberFormatException exception) {
            UiDialogs.showError("Publication year must be a whole number.");
        } catch (LibraryException exception) {
            UiDialogs.showError("Book could not be saved.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(titleField);
    }

}
