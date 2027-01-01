package main.java.library.uis.controllers.categories;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Category;
import main.java.library.uis.UiContext;
import main.java.library.uis.UiDialogs;
import main.java.library.uis.TableContextMenus;

public class CategoryController {
    @FXML private TextField searchField;
    @FXML private TableView<Category> categoryTable;
    @FXML private TableColumn<Category, Integer> idColumn;
    @FXML private TableColumn<Category, String> nameColumn;
    @FXML private TableColumn<Category, String> descriptionColumn;
    @FXML private Button addButton;

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        descriptionColumn.setCellValueFactory(new PropertyValueFactory<>("description"));
        boolean canEdit = UiContext.get().isStaffOrAdmin();
        addButton.setVisible(canEdit);
        addButton.setManaged(canEdit);
        TableContextMenus.install(categoryTable, category -> {
            MenuItem details = new MenuItem("Details");
            details.setOnAction(event -> showDetails());
            MenuItem edit = new MenuItem("Edit");
            edit.setVisible(canEdit);
            edit.setOnAction(event -> editCategory());
            MenuItem delete = new MenuItem("Delete");
            delete.setVisible(canEdit);
            delete.setOnAction(event -> deleteCategory());
            return new ContextMenu(details, edit, delete);
        });
        refresh();
    }

    private void refresh() {
        try {
            categoryTable.getItems().setAll(UiContext.get().categories.listAll());
            search();
        } catch (LibraryException exception) {
            UiDialogs.showError("Categories could not be loaded.", exception);
        }
    }

    @FXML
    private void search() {
        String query = searchField.getText().trim();
        try {
            categoryTable.getItems().setAll(query.isEmpty()
                    ? UiContext.get().categories.listAll()
                    : UiContext.get().categories.findByName(query));
        } catch (LibraryException exception) {
            UiDialogs.showError("Categories could not be searched.", exception);
        }
    }

    @FXML
    private void createCategory() {
        showForm(null);
    }

    @FXML
    private void editCategory() {
        Category selected = categoryTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a category first.");
            return;
        }
        showForm(selected);
    }

    private void showForm(Category category) {
        try {
            UiDialogs.showModal("/library/uis/views/categories/CategoryFormModal.fxml",
                    category == null ? "Add category" : "Edit category", CategoryFormController.class,
                    controller -> controller.configure(category));
            refresh();
        } catch (java.io.IOException exception) {
            UiDialogs.showError("The category form could not be opened.", exception);
        }
    }

    @FXML
    private void showDetails() {
        Category selected = categoryTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a category first.");
            return;
        }
        try {
            Category details = UiContext.get().categories.findById(selected.getId());
            UiDialogs.showModal("/library/uis/views/categories/CategoryDetailsView.fxml",
                    "Category details", CategoryDetailsController.class,
                    controller -> controller.configure(details));
        } catch (java.io.IOException | LibraryException exception) {
            UiDialogs.showError("Category details could not be opened.", exception);
        }
    }

    @FXML
    private void deleteCategory() {
        Category selected = categoryTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiDialogs.showInformation("Select a category first.");
            return;
        }
        if (!UiDialogs.confirm("Delete category", "Delete \"" + selected.getName() + "\"?")) {
            return;
        }
        try {
            UiContext context = UiContext.get();
            context.categories.deleteCategory(context.getCurrentUser().getId(), selected.getId());
            refresh();
        } catch (LibraryException exception) {
            UiDialogs.showError("Category could not be deleted.", exception);
        }
    }

}
