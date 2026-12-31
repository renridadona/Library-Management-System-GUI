package main.java.library.uis;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;
import java.net.URL;

public final class ViewLoader {
    private ViewLoader() {
    }

    public static Parent load(String resourcePath) throws IOException {
        URL resource = ViewLoader.class.getResource(resourcePath);
        if (resource == null) {
            throw new IllegalArgumentException("FXML resource not found: " + resourcePath);
        }
        return FXMLLoader.load(resource);
    }
}
