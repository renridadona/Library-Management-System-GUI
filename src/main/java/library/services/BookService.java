package main.java.library.services;

import java.util.List;

import main.java.library.daos.JdbcBookCopyDao;
import main.java.library.daos.JdbcBookDao;
import main.java.library.daos.JdbcCategoryDao;
import main.java.library.daos.JdbcUserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.BookCopyDao;
import main.java.library.interfaces.BookDao;
import main.java.library.interfaces.CategoryDao;
import main.java.library.interfaces.UserDao;
import main.java.library.models.catalogs.Book;

/**
 * Book catalog use cases. Reads are open; mutations require active staff/admin.
 */
public final class BookService {

    private static final int MAX_TITLE_LENGTH = 300;
    private static final int MAX_AUTHOR_LENGTH = 300;
    private static final int MAX_ISBN_LENGTH = 20;
    private static final int MAX_DESCRIPTION_LENGTH = 50_000;

    private final BookDao bookDao;
    private final BookCopyDao bookCopyDao;
    private final CategoryDao categoryDao;
    private final UserDao userDao;

    public BookService() {
        this(new JdbcBookDao(), new JdbcCategoryDao(), new JdbcUserDao(), new JdbcBookCopyDao());
    }

    public BookService(BookDao bookDao, CategoryDao categoryDao, UserDao userDao) {
        this(bookDao, categoryDao, userDao, new JdbcBookCopyDao());
    }

    public BookService(BookDao bookDao, CategoryDao categoryDao, UserDao userDao, BookCopyDao bookCopyDao) {
        if (bookDao == null || categoryDao == null || userDao == null || bookCopyDao == null) {
            throw new IllegalArgumentException("BookDao, CategoryDao, UserDao, and BookCopyDao are required.");
        }
        this.bookDao = bookDao;
        this.bookCopyDao = bookCopyDao;
        this.categoryDao = categoryDao;
        this.userDao = userDao;
    }

    public List<Book> listAll() throws LibraryException {
        try {
            return bookDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("Books could not be listed.", exception);
        }
    }

    public Book findById(int bookId) throws LibraryException {
        requireId(bookId, "Book id");
        try {
            Book book = bookDao.findById(bookId);
            if (book != null) {
                book.setCopies(bookCopyDao.listByBookId(bookId));
            }
            return book;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book could not be loaded.", exception);
        }
    }

    public List<Book> findByNameOrAuthor(String query) throws LibraryException {
        String normalized = query == null ? "" : query.trim();
        if (normalized.isEmpty()) {
            throw new LibraryException("Enter a book title or author to search.");
        }
        if (normalized.length() > Math.max(MAX_TITLE_LENGTH, MAX_AUTHOR_LENGTH)) {
            throw new LibraryException("Book title or author search must be at most 300 characters.");
        }
        try {
            return bookDao.findByNameOrAuthor(normalized);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Books could not be searched by title or author.", exception);
        }
    }

    public Book createBook(int actorUserId, Book book) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        Book normalized = normalize(book, false);
        requireCategoryExists(normalized.getCategoryId());
        try {
            if (!bookDao.create(normalized)) {
                throw new LibraryException("Book was not created.");
            }
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Book details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book could not be created; its ISBN may already be in use.", exception);
        }
    }

    public void updateBook(int actorUserId, Book book) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        Book normalized = normalize(book, true);
        requireCategoryExists(normalized.getCategoryId());
        try {
            if (!bookDao.update(normalized)) {
                throw new LibraryException("Book was not updated; it may no longer exist.");
            }
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Book details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book could not be updated; its ISBN may already be in use.", exception);
        }
    }

    /**
     * Deletes only when the database confirms that no copies reference the book.
     */
    public void deleteBook(int actorUserId, int bookId) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        requireId(bookId, "Book id");
        try {
            if (!bookDao.delete(bookId)) {
                throw new LibraryException("Book was not deleted; it may be missing or still have copies.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book could not be deleted; remove its copies first.", exception);
        }
    }

    private void requireCategoryExists(int categoryId) throws LibraryException {
        try {
            if (categoryDao.findById(categoryId) == null) {
                throw new LibraryException("The selected category does not exist.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("The selected category could not be verified.", exception);
        }
    }

    private Book normalize(Book book, boolean requireExistingId) throws LibraryException {
        if (book == null)
            throw new LibraryException("Book details are required.");
        if (requireExistingId)
            requireId(book.getId(), "Book id");
        requireId(book.getCategoryId(), "Category id");

        String title = requiredText("Title", book.getTitle(), MAX_TITLE_LENGTH);
        String author = requiredText("Author", book.getAuthor(), MAX_AUTHOR_LENGTH);
        int year = book.getPublicationYear();
        if (year < 1 || year > 9999) {
            throw new LibraryException("Publication year must be between 1 and 9999.");
        }

        String isbn = optionalText("ISBN", book.getIsbn(), MAX_ISBN_LENGTH);
        String description = optionalText("Description", book.getDescription(), MAX_DESCRIPTION_LENGTH);
        Book normalized = new Book();
        normalized.setId(book.getId());
        normalized.setTitle(title);
        normalized.setAuthor(author);
        normalized.setIsbn(isbn);
        normalized.setDescription(description);
        normalized.setCategoryId(book.getCategoryId());
        normalized.setPublicationYear(year);
        return normalized;
    }

    private String requiredText(String field, String value, int maxLength) throws LibraryException {
        String cleaned = value == null ? "" : value.trim();
        if (cleaned.isEmpty())
            throw new LibraryException(field + " is required.");
        if (cleaned.length() > maxLength) {
            throw new LibraryException(field + " must be at most " + maxLength + " characters.");
        }
        if (cleaned.indexOf('\0') >= 0)
            throw new LibraryException(field + " cannot contain NUL characters.");
        return cleaned;
    }

    private String optionalText(String field, String value, int maxLength) throws LibraryException {
        if (value == null || value.isBlank())
            return null;
        String cleaned = value.trim();
        if (cleaned.length() > maxLength) {
            throw new LibraryException(field + " must be at most " + maxLength + " characters.");
        }
        if (cleaned.indexOf('\0') >= 0)
            throw new LibraryException(field + " cannot contain NUL characters.");
        return cleaned;
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0)
            throw new LibraryException(label + " must be a positive number.");
    }
}
