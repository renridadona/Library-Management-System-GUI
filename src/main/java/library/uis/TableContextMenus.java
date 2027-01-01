package main.java.library.uis;

import java.util.function.Function;

import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;

public final class TableContextMenus {
    private static final Object MENU_KEY = new Object();

    private TableContextMenus() {
    }

    public static <T> void install(TableView<T> table, Function<T, ContextMenu> menuFactory) {
        ContextMenu[] activeMenu = new ContextMenu[1];
        table.setRowFactory(view -> {
            TableRow<T> row = new TableRow<>();
            row.itemProperty().addListener((observable, oldItem, newItem) -> {
                Object cachedMenu = row.getProperties().remove(MENU_KEY);
                if (cachedMenu instanceof ContextMenu menu) {
                    if (activeMenu[0] == menu) {
                        activeMenu[0] = null;
                    }
                    menu.hide();
                }
            });
            row.setOnContextMenuRequested(event -> {
                if (activeMenu[0] != null) {
                    activeMenu[0].hide();
                    activeMenu[0] = null;
                }
                if (row.isEmpty()) {
                    return;
                }
                view.getSelectionModel().select(row.getIndex());
                Object cachedMenu = row.getProperties().get(MENU_KEY);
                ContextMenu menu;
                if (cachedMenu instanceof ContextMenu existingMenu) {
                    menu = existingMenu;
                } else {
                    menu = menuFactory.apply(row.getItem());
                    if (menu != null) {
                        row.getProperties().put(MENU_KEY, menu);
                        menu.setOnHidden(hiddenEvent -> {
                            if (activeMenu[0] == menu) {
                                activeMenu[0] = null;
                            }
                        });
                    }
                }
                if (menu != null && menu.getItems().stream().anyMatch(MenuItem::isVisible)) {
                    activeMenu[0] = menu;
                    menu.show(row, event.getScreenX(), event.getScreenY());
                    event.consume();
                }
            });
            return row;
        });
    }
}
