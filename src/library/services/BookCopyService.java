package library.services;

import java.util.List;

import library.daos.BookCopyDao;
import library.daos.BookDao;
import library.daos.UserDao;
import library.exceptions.LibraryException;
import library.models.catalogs.Book;
import library.models.catalogs.BookCopy;
import library.models.catalogs.CopyStatus;

/**
 * Physical-copy inventory use cases. Copies are withdrawn, not hard-deleted.
 */
public final class BookCopyService {

    private static final int MAX_BARCODE_LENGTH = 100;

    private final BookCopyDao bookCopyDao;
    private final BookDao bookDao;
    private final UserDao userDao;

    public BookCopyService() {
        this(new BookCopyDao(), new BookDao(), new UserDao());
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

    public void updateBarcode(int actorUserId, int copyId, String barcode) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        requireId(copyId, "Book copy id");
        String normalizedBarcode = normalizeBarcode(barcode);
        BookCopy copy = findById(copyId);
        if (copy == null)
            throw new LibraryException("Book copy does not exist.");
        CopyStatus expectedStatus = copy.getStatus();
        copy.setBarcode(normalizedBarcode);
        try {
            if (!bookCopyDao.updateIfNotOnLoan(copy, expectedStatus)) {
                throw new LibraryException(
                        "Barcode was not changed; the copy may be checked out or changed concurrently.");
            }
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Barcode is invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Barcode could not be changed; it may already be in use.", exception);
        }
    }

    public void changeStatus(int actorUserId, int copyId, CopyStatus newStatus) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        requireId(copyId, "Book copy id");
        if (newStatus == null)
            throw new LibraryException("Book copy status is required.");
        BookCopy copy = findById(copyId);
        if (copy == null)
            throw new LibraryException("Book copy does not exist.");
        if (copy.getStatus() == CopyStatus.WITHDRAWN && newStatus != CopyStatus.WITHDRAWN) {
            throw new LibraryException("A withdrawn copy cannot be returned to circulation.");
        }
        CopyStatus expectedStatus = copy.getStatus();
        copy.setStatus(newStatus);
        try {
            if (!bookCopyDao.updateIfNotOnLoan(copy, expectedStatus)) {
                throw new LibraryException(
                        "Copy status was not changed; the copy may be checked out or changed concurrently.");
            }
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Book copy status is invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy status could not be changed.", exception);
        }
    }

    public void withdrawCopy(int actorUserId, int copyId) throws LibraryException {
        changeStatus(actorUserId, copyId, CopyStatus.WITHDRAWN);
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
