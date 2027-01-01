package main.java.library.uis;

import java.io.IOException;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.services.BookCopyService;
import main.java.library.services.BookService;
import main.java.library.services.CategoryService;
import main.java.library.services.FineService;
import main.java.library.services.LoanService;
import main.java.library.services.MemberService;
import main.java.library.services.StaffService;
import main.java.library.services.UserService;
import main.java.library.uis.controllers.MainFormController;
import main.java.library.uis.controllers.books.BookCopyController;

public final class UiContext {
    public final UserService users = new UserService();
    public final BookService books = new BookService();
    public final BookCopyService copies = new BookCopyService();
    public final CategoryService categories = new CategoryService();
    public final MemberService members = new MemberService();
    public final StaffService staff = new StaffService();
    public final LoanService loans = new LoanService();
    public final FineService fines = new FineService();

    private static UiContext instance;

    private final Stage primaryStage;
    private User currentUser;
    private StackPane contentArea;
    private Integer borrowingHistoryUserId;
    private Integer fineAdjustmentHistoryId;

    private UiContext(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    public static void initialize(Stage primaryStage) {
        instance = new UiContext(primaryStage);
    }

    public static UiContext get() {
        if (instance == null) {
            throw new IllegalStateException("The JavaFX application context has not been initialized.");
        }
        return instance;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public User getCurrentUser() {
        if (currentUser == null) {
            throw new IllegalStateException("No user is signed in.");
        }
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        if (currentUser == null || !currentUser.isActive()) {
            throw new IllegalArgumentException("An active authenticated user is required.");
        }
        this.currentUser = currentUser;
    }

    public boolean isStaffOrAdmin() {
        Role role = getCurrentUser().getRole();
        return role == Role.STAFF || role == Role.ADMIN;
    }

    public boolean isAdmin() {
        return getCurrentUser().getRole() == Role.ADMIN;
    }

    public void showLogin() {
        currentUser = null;
        try {
            Parent login = ViewLoader.load("/library/uis/views/LoginFormView.fxml");
            primaryStage.setTitle("Library Management System - Sign in");
            primaryStage.setScene(new Scene(login, 480, 420));
            primaryStage.show();
        } catch (IOException exception) {
            throw new IllegalStateException("The sign-in screen could not be loaded.", exception);
        }
    }

    public void showMain() {
        try {
            ViewLoader.LoadedView<MainFormController> loaded = ViewLoader.load(
                    "/library/uis/views/MainFormView.fxml", MainFormController.class);
            primaryStage.setTitle("Library Management System");
            primaryStage.setScene(new Scene(loaded.view(), 1100, 720));
            primaryStage.show();
            loaded.controller().attachContentArea();
        } catch (IOException exception) {
            throw new IllegalStateException("The main screen could not be loaded.", exception);
        }
    }

    public void showPage(String resourcePath) {
        if (contentArea == null) {
            throw new IllegalStateException("The main content area is not available.");
        }
        try {
            contentArea.getChildren().setAll(ViewLoader.load(resourcePath));
        } catch (IOException exception) {
            UiDialogs.showError("The requested screen could not be loaded.", exception);
        }
    }

    public boolean showBookCopiesFor(Book book) {
        if (book == null || book.getId() <= 0) {
            throw new IllegalArgumentException("A book with a valid id is required.");
        }
        if (contentArea == null) {
            throw new IllegalStateException("The main content area is not available.");
        }
        try {
            ViewLoader.LoadedView<BookCopyController> loaded = ViewLoader.load(
                    "/library/uis/views/books/BookCopyView.fxml", BookCopyController.class);
            loaded.controller().configureForBook(book);
            contentArea.getChildren().setAll(loaded.view());
            return true;
        } catch (IOException | LibraryException exception) {
            UiDialogs.showError("Book copy details could not be loaded.", exception);
            return false;
        }
    }

    public int getBorrowingHistoryUserId() {
        return borrowingHistoryUserId == null ? getCurrentUser().getId() : borrowingHistoryUserId;
    }

    public void showBorrowingHistoryFor(int borrowerUserId) {
        borrowingHistoryUserId = borrowerUserId;
        showPage("/library/uis/views/loans/BorrowingHistoryView.fxml");
    }

    public void showOwnBorrowingHistory() {
        borrowingHistoryUserId = null;
        showPage("/library/uis/views/loans/BorrowingHistoryView.fxml");
    }

    public void showFineAdjustmentHistory(int fineId) {
        if (fineId <= 0) {
            throw new IllegalArgumentException("Fine id must be positive.");
        }
        fineAdjustmentHistoryId = fineId;
        showPage("/library/uis/views/loans/fines/FineAdjustmentView.fxml");
    }

    public Integer consumeFineAdjustmentHistoryId() {
        Integer fineId = fineAdjustmentHistoryId;
        fineAdjustmentHistoryId = null;
        return fineId;
    }

    public void setContentArea(StackPane contentArea) {
        this.contentArea = contentArea;
    }
}
