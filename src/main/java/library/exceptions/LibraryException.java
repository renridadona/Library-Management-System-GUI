package main.java.library.exceptions;

// ===== Shared error type and validation rules (used by Library and MainMenu) =====

/**
 * Thrown whenever a business rule or validation rule is broken.
 * The message is always written so it can be shown directly to the user.
 */
public class LibraryException extends Exception {

    public LibraryException(String message) {
        super(message);
    }

    public LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}
