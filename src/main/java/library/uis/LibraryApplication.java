package main.java.library.uis;

import javafx.application.Application;
import javafx.stage.Stage;

public final class LibraryApplication extends Application {
    @Override
    public void start(Stage primaryStage) {
        UiContext.initialize(primaryStage);
        UiContext.get().showLogin();
    }
}
