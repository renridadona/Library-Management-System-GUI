package main.java.library;

import main.java.library.uis.SwingLibraryApp;

public class Main {
    static void main(String[] args) {
//        try (Connection connection = DatabaseConnection.getConnection()) {
//            if (!connection.isValid(2)) {
//                System.err.println("The configured PostgreSQL connection is not valid.");
//                return;
//            }
//        } catch (SQLException exception) {
//            System.err.println("Cannot connect to PostgreSQL: " +
//                    exception.getMessage());
//            return;
//        }
//
//        MainMenu menu = new MainMenu();
//        if (args.length == 1 && "--bootstrap-admin".equals(args[0])) {
//            try {
//                menu.bootstrapFirstAdmin();
//            } catch (LibraryException exception) {
//                System.err.println("Administrator bootstrap failed: " +
//                        exception.getMessage());
//            }
//            return;
//        }
//        if (args.length != 0) {
//            System.err.println("Usage: library.Main [--bootstrap-admin]");
//            return;
//        }
//        menu.run();
         SwingLibraryApp.launch();
    }
}