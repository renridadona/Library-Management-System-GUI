package main.java.library.uis.controllers.categories;

import javafx.fxml.FXML;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Category;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;

public class CategoryFormController {
    @FXML private TextField nameField;
    @FXML private TextArea descriptionArea;
    private Category existingCategory;

    public void configure(Category category) {
        existingCategory = category;
        if (category != null) {
            nameField.setText(category.getName());
            descriptionArea.setText(category.getDescription());
        }
    }

    @FXML
    private void save() {
        Category category = new Category();
        if (existingCategory != null) {
            category.setId(existingCategory.getId());
        }
        category.setName(nameField.getText());
        category.setDescription(descriptionArea.getText());
        try {
            UiContext context = UiContext.get();
            if (existingCategory == null) {
                context.categories.createCategory(context.getCurrentUser().getId(), category);
            } else {
                context.categories.updateCategory(context.getCurrentUser().getId(), category);
            }
            UiDialogs.close(nameField);
        } catch (LibraryException exception) {
            UiDialogs.showError("Category could not be saved.", exception);
        }
    }

    @FXML
    private void cancel() {
        UiDialogs.close(nameField);
    }

}
