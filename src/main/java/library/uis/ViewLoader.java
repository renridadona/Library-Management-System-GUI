package main.java.library.uis;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

public final class ViewLoader {
    private ViewLoader() {
    }

    public static Parent load(String resourcePath) throws IOException {
        return new FXMLLoader(requireResource(resourcePath)).load();
    }

    public static <T> LoadedView<T> load(String resourcePath, Class<T> controllerType) throws IOException {
        Objects.requireNonNull(controllerType, "Controller type is required.");
        FXMLLoader loader = new FXMLLoader(requireResource(resourcePath));
        Parent view = loader.load();
        Object controller = loader.getController();
        if (controller == null) {
            throw new IllegalStateException("FXML resource has no controller: " + resourcePath);
        }
        return new LoadedView<>(view, controllerType.cast(controller));
    }

    private static URL requireResource(String resourcePath) {
        URL resource = ViewLoader.class.getResource(resourcePath);
        if (resource == null) {
            throw new IllegalArgumentException("FXML resource not found: " + resourcePath);
        }
        return resource;
    }

    public record LoadedView<T>(Parent view, T controller) {
    }
}
