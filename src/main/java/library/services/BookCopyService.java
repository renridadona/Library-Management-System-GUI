package main.java.library.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import main.java.library.daos.JdbcBookCopyDao;
import main.java.library.daos.JdbcBookDao;
import main.java.library.daos.JdbcUserDao;
import main.java.library.interfaces.BookCopyDao;
import main.java.library.interfaces.BookDao;
import main.java.library.interfaces.UserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;

/**
 * Physical-copy inventory use cases. Copies are withdrawn, not hard-deleted.
 */
public final class BookCopyService {

    private static final int MAX_BARCODE_LENGTH = 100;

    private final BookCopyDao bookCopyDao;
    private final BookDao bookDao;
    private final UserDao userDao;

    public BookCopyService() {
        this(new JdbcBookCopyDao(), new JdbcBookDao(), new JdbcUserDao());
    }

    public BookCopyService(BookCopyDao bookCopyDao, BookDao bookDao, UserDao userDao) {
        if (bookCopyDao == null || bookDao == null || userDao == null) {
            throw new IllegalArgumentException("BookCopyDao, BookDao, and UserDao are required.");
        }
        this.bookCopyDao = bookCopyDao;
        this.bookDao = bookDao;
        this.userDao = userDao;
    }

    public List<BookCopy> listAll() throws LibraryException {
        try {
            return bookCopyDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copies could not be listed.", exception);
        }
    }

    /**
     * Filters an already-loaded copy list by book title or barcode and by the
     * displayed status (AVAILABLE, BORROWED, LOST, DAMAGED, or WITHDRAWN).
     * A blank search or status of null, blank, or ALL leaves that filter unset.
     */
    public List<BookCopy> filterCopies(List<BookCopy> copies, String searchText, String statusFilter) {
        List<BookCopy> filtered = new ArrayList<>();
        if (copies == null || copies.isEmpty())
            return filtered;

        String query = searchText == null ? "" : searchText.trim().toLowerCase(Locale.ROOT);
        String status = statusFilter == null ? "" : statusFilter.trim();
        boolean filterByStatus = !status.isEmpty() && !status.equalsIgnoreCase("ALL");

        for (BookCopy copy : copies) {
            if (copy == null)
                continue;
            boolean matchesText = query.isEmpty()
                    || containsIgnoreCase(copy.getTitle(), query)
                    || containsIgnoreCase(copy.getBarcode(), query);
            boolean matchesStatus = !filterByStatus
                    || (status.equalsIgnoreCase("INCIRCULATION")
                            ? copy.getStatus() == CopyStatus.INCIRCULATION
                            : copy.getDisplayStatus().equalsIgnoreCase(status));
            if (matchesText && matchesStatus)
                filtered.add(copy);
        }
        return filtered;
    }

    private boolean containsIgnoreCase(String value, String lowerCaseQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerCaseQuery);
    }

    public BookCopy findById(int copyId) throws LibraryException {
        requireId(copyId, "Book copy id");
        try {
            return bookCopyDao.findById(copyId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy could not be loaded.", exception);
        }
    }

    public BookCopy createCopy(int actorUserId, BookCopy copy) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        if (copy == null)
            throw new LibraryException("Book copy details are required.");
        requireId(copy.getBookId(), "Book id");
        String barcode = normalizeBarcode(copy.getBarcode());
        if (copy.getStatus() != null && copy.getStatus() != CopyStatus.INCIRCULATION) {
            throw new LibraryException("A new copy must start in circulation; change its status afterward if needed.");
        }
        requireBookExists(copy.getBookId());

        BookCopy normalized = new BookCopy();
        normalized.setBookId(copy.getBookId());
        normalized.setBarcode(barcode);
        normalized.setStatus(CopyStatus.INCIRCULATION);
        try {
            if (!bookCopyDao.create(normalized)) {
                throw new LibraryException("Book copy was not created.");
            }
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Book copy details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy could not be created; its barcode may already be in use.", exception);
        }
    }

    public boolean deleteCopy(int actorUserId, int copyId) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        requireId(copyId, "Book copy id");
        try {
            return bookCopyDao.delete(copyId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy could not be deleted.", exception);
        }
    }

    public void updateCopy(int actorUserId, BookCopy updates) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        if (updates == null)
            throw new LibraryException("Book copy details are required.");
        requireId(updates.getId(), "Book copy id");
        String normalizedBarcode = normalizeBarcode(updates.getBarcode());
        if (updates.getStatus() == null)
            throw new LibraryException("Book copy status is required.");

        BookCopy copy = findById(updates.getId());
        if (copy == null)
            throw new LibraryException("Book copy does not exist.");
        if (copy.getStatus() == CopyStatus.WITHDRAWN && updates.getStatus() != CopyStatus.WITHDRAWN) {
            throw new LibraryException("A withdrawn copy cannot be returned to circulation.");
        }

        CopyStatus expectedStatus = copy.getStatus();
        copy.setBarcode(normalizedBarcode);
        copy.setStatus(updates.getStatus());
        try {
            if (!bookCopyDao.updateIfNotOnLoan(copy, expectedStatus)) {
                throw new LibraryException("Copy was not updated; it may be checked out or changed concurrently.");
            }
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Book copy details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy could not be updated; its barcode may already be in use.", exception);
        }
    }

    private void requireBookExists(int bookId) throws LibraryException {
        try {
            Book book = bookDao.findById(bookId);
            if (book == null)
                throw new LibraryException("The selected book does not exist.");
        } catch (IllegalStateException exception) {
            throw new LibraryException("The selected book could not be verified.", exception);
        }
    }

    private String normalizeBarcode(String barcode) throws LibraryException {
        String normalized = barcode == null ? "" : barcode.trim();
        if (normalized.isEmpty())
            throw new LibraryException("Barcode is required.");
        if (normalized.length() > MAX_BARCODE_LENGTH) {
            throw new LibraryException("Barcode must be at most " + MAX_BARCODE_LENGTH + " characters.");
        }
        if (normalized.indexOf('\0') >= 0 || normalized.indexOf('\n') >= 0 || normalized.indexOf('\r') >= 0) {
            throw new LibraryException("Barcode cannot contain NUL characters or line breaks.");
        }
        return normalized;
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0)
            throw new LibraryException(label + " must be a positive number.");
    }
}
